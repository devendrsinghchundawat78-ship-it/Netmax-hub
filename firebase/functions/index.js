/*
 * NETMAX trusted backend.
 *
 * Secrets are environment values in Firebase/Cloud Secret Manager:
 *   NETMAX_ADMIN_PASSWORD_HASH=scrypt:<salt-base64>:<digest-base64>
 * Never send this value, Firebase Admin credentials, media signing keys, or FCM
 * server credentials to the Android client or GitHub source tree.
 */
const { onRequest } = require('firebase-functions/v2/https');
const { defineSecret } = require('firebase-functions/params');
const { logger } = require('firebase-functions');
const admin = require('firebase-admin');
const crypto = require('crypto');
admin.initializeApp();
const db = admin.firestore();
const REGION = 'us-central1';
const SESSION_MS = 30 * 60 * 1000;
const adminPasswordHash = defineSecret('NETMAX_ADMIN_PASSWORD_HASH');

const json = (res, status, data) => res.status(status).set('Cache-Control', 'no-store').json(data);
const sha256 = (input) => crypto.createHash('sha256').update(input).digest('hex');

function configuredHash() {
  const raw = adminPasswordHash.value() || '';
  const [algorithm, salt, digest] = raw.split(':');
  if (algorithm !== 'scrypt' || !salt || !digest) return null;
  return { salt: Buffer.from(salt, 'base64'), digest: Buffer.from(digest, 'base64') };
}
function verifyPassword(password) {
  const secret = configuredHash();
  if (!secret) throw new Error('Admin password verifier is not configured on the server.');
  const candidate = crypto.scryptSync(password, secret.salt, secret.digest.length);
  return candidate.length === secret.digest.length && crypto.timingSafeEqual(candidate, secret.digest);
}
async function consumeRateLimit(request) {
  const key = sha256(`${request.ip || 'unknown'}:${request.get('user-agent') || ''}`);
  const ref = db.doc(`netmaxRateLimits/${key}`);
  const now = Date.now();
  return db.runTransaction(async (transaction) => {
    const previous = (await transaction.get(ref)).data() || { startedAt: now, count: 0 };
    const windowStart = previous.startedAt > now - 60_000 ? previous.startedAt : now;
    const count = windowStart === previous.startedAt ? previous.count + 1 : 1;
    transaction.set(ref, { startedAt: windowStart, count, updatedAt: admin.firestore.FieldValue.serverTimestamp() });
    return count <= 5;
  });
}
async function requireSession(request) {
  const token = (request.get('authorization') || '').replace(/^Bearer\s+/i, '');
  if (!token) throw new Error('Admin session required.');
  const id = sha256(token);
  const snapshot = await db.doc(`netmaxAdminSessions/${id}`).get();
  const session = snapshot.data();
  if (!session || session.expiresAtEpochMs <= Date.now()) throw new Error('Admin session expired.');
  return { id, session };
}
async function audit(session, action, target = '', metadata = {}) {
  await db.collection('netmaxAdminActivity').add({
    uid: session.uid || '', action, target, metadata, createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });
}

function safeControls(value = {}) {
  return {
    maintenance: Boolean(value.maintenance),
    maintenanceMessage: String(value.maintenanceMessage || 'NETMAX is receiving an upgrade. Please check back shortly.').slice(0, 300),
    forceUpdate: Boolean(value.forceUpdate),
    minimumVersionCode: Math.max(0, Number(value.minimumVersionCode || 0)),
    updateUrl: String(value.updateUrl || '').slice(0, 2048),
    streamingEnabled: value.streamingEnabled !== false,
    downloadsEnabled: value.downloadsEnabled !== false,
    registrationEnabled: value.registrationEnabled !== false,
    adsEnabled: Boolean(value.adsEnabled),
    autoPlay: value.autoPlay !== false,
    autoResume: value.autoResume !== false,
    announcementEnabled: Boolean(value.announcementEnabled),
    announcementTitle: String(value.announcementTitle || '').slice(0, 100),
    announcementBody: String(value.announcementBody || '').slice(0, 500),
  };
}

exports.verifyNetmaxAdmin = onRequest({ region: REGION, cors: false, secrets: [adminPasswordHash] }, async (request, response) => {
  if (request.method !== 'POST') return json(response, 405, { message: 'POST required.' });
  if (!(await consumeRateLimit(request))) return json(response, 429, { message: 'Too many attempts. Please wait before trying again.' });
  const password = String(request.body?.password || '');
  const firebaseIdToken = String(request.body?.firebaseIdToken || '');
  try {
    if (!firebaseIdToken) return json(response, 401, { message: 'Firebase sign-in is required before NETMAX Studio access.' });
    const decoded = await admin.auth().verifyIdToken(firebaseIdToken);
    if (!verifyPassword(password)) return json(response, 401, { message: 'Admin access denied.' });
    // Preserve existing claims while granting the server-authorized NETMAX role.
    const firebaseUser = await admin.auth().getUser(decoded.uid);
    await admin.auth().setCustomUserClaims(decoded.uid, { ...(firebaseUser.customClaims || {}), admin: true });
    const token = crypto.randomBytes(32).toString('base64url');
    const expiresAtEpochMs = Date.now() + SESSION_MS;
    await db.doc(`netmaxAdminSessions/${sha256(token)}`).set({ uid: decoded.uid, expiresAtEpochMs, createdAt: admin.firestore.FieldValue.serverTimestamp() });
    return json(response, 200, { token, expiresAtEpochMs, firebaseClaimsRefreshed: true });
  } catch (error) {
    logger.error('NETMAX admin verification failed', error);
    return json(response, 503, { message: 'Admin verifier is unavailable.' });
  }
});

exports.publicNetmaxConfig = onRequest({ region: REGION, cors: true }, async (request, response) => {
  if (request.method !== 'GET') return json(response, 405, { message: 'GET required.' });
  const snapshot = await db.doc('netmaxConfig/public').get();
  return response.status(200).set('Cache-Control', 'public, max-age=60').json(safeControls(snapshot.data() || {}));
});

exports.updateNetmaxConfig = onRequest({ region: REGION, cors: false }, async (request, response) => {
  if (request.method !== 'PUT') return json(response, 405, { message: 'PUT required.' });
  try {
    const session = await requireSession(request);
    const controls = safeControls(request.body || {});
    await db.doc('netmaxConfig/public').set({ ...controls, updatedAt: admin.firestore.FieldValue.serverTimestamp() }, { merge: true });
    await audit(session, 'controls_published');
    return json(response, 200, controls);
  } catch (error) { return json(response, 401, { message: error.message || 'Unauthorized.' }); }
});

exports.upsertNetmaxCatalog = onRequest({ region: REGION, cors: false }, async (request, response) => {
  if (request.method !== 'PUT') return json(response, 405, { message: 'PUT required.' });
  try {
    const session = await requireSession(request);
    const entryId = String(request.body?.entryId || '').replace(/[^A-Za-z0-9_-]/g, '');
    if (!entryId) return json(response, 400, { message: 'Valid catalog entryId required.' });
    const payload = request.body?.payload || {};
    await db.doc(`netmaxCatalog/${entryId}`).set({ ...payload, updatedAt: admin.firestore.FieldValue.serverTimestamp() }, { merge: true });
    await audit(session, 'catalog_updated', entryId);
    return json(response, 200, { ok: true });
  } catch (error) { return json(response, 401, { message: error.message || 'Unauthorized.' }); }
});

const { onDocumentCreated } = require('firebase-functions/v2/firestore');
const { onSchedule } = require('firebase-functions/v2/scheduler');

async function deliverNetmaxNotificationJob(reference, job) {
  if (!job || job.status !== 'queued' || Number(job.scheduledAtEpochMs || 0) > Date.now()) return;
  // Claim atomically so a schedule invocation and document trigger cannot send twice.
  const claimed = await db.runTransaction(async (transaction) => {
    const latest = await transaction.get(reference);
    const data = latest.data();
    if (!data || data.status !== 'queued' || Number(data.scheduledAtEpochMs || 0) > Date.now()) return false;
    transaction.update(reference, { status: 'sending', sendingAt: admin.firestore.FieldValue.serverTimestamp() });
    return true;
  });
  if (!claimed) return;

  try {
    const userDocuments = job.targetUserId
      ? [await db.doc(`users/${job.targetUserId}`).get()]
      : (await db.collection('users').where('netmaxPushToken', '!=', null).limit(500).get()).docs;
    const messages = userDocuments
      .map((document) => document.data()?.netmaxPushToken)
      .filter((token) => typeof token === 'string' && token.length > 20)
      .map((token) => ({ token, notification: { title: String(job.title || 'NETMAX'), body: String(job.body || '') }, data: { netmaxType: 'announcement' }, android: { priority: 'high' } }));
    if (messages.length) await admin.messaging().sendEach(messages);
    await reference.set({ status: 'sent', deliveredCount: messages.length, sentAt: admin.firestore.FieldValue.serverTimestamp() }, { merge: true });
  } catch (error) {
    logger.error('NETMAX notification delivery failed', error);
    await reference.set({ status: 'failed', error: String(error.message || error).slice(0, 500), failedAt: admin.firestore.FieldValue.serverTimestamp() }, { merge: true });
  }
}

exports.deliverNetmaxNotification = onDocumentCreated({ region: REGION, document: 'netmaxNotificationJobs/{jobId}' }, async (event) => {
  await deliverNetmaxNotificationJob(event.data.ref, event.data.data());
});

exports.deliverScheduledNetmaxNotifications = onSchedule({ region: REGION, schedule: 'every 5 minutes' }, async () => {
  // Client-side time filtering avoids requiring a composite Firestore index.
  const queued = await db.collection('netmaxNotificationJobs').where('status', '==', 'queued').limit(100).get();
  await Promise.all(queued.docs.filter((document) => Number(document.data().scheduledAtEpochMs || 0) <= Date.now()).map((document) => deliverNetmaxNotificationJob(document.ref, document.data())));
});

const netmaxOtpSecret = defineSecret('NETMAX_OTP_SECRET');
const twilioAccountSid = defineSecret('TWILIO_ACCOUNT_SID');
const twilioAuthToken = defineSecret('TWILIO_AUTH_TOKEN');
const twilioFromNumber = defineSecret('TWILIO_FROM_NUMBER');
const OTP_TTL_MS = 5 * 60 * 1000;

const otpHash = (phone, code) => crypto.createHmac('sha256', netmaxOtpSecret.value()).update(`${phone}:${code}`).digest('hex');
const phoneKey = (phone) => sha256(phone);
function normalizedPhone(value) {
  const phone = String(value || '').replace(/\s/g, '');
  if (!/^\+[1-9]\d{7,14}$/.test(phone)) throw new Error('Use an E.164 phone number, for example +919876543210.');
  return phone;
}
async function sendTwilioOtp(phone, code) {
  const sid = twilioAccountSid.value();
  const token = twilioAuthToken.value();
  const from = twilioFromNumber.value();
  if (!sid || !token || !from) throw new Error('OTP SMS provider is not configured.');
  const body = new URLSearchParams({ To: phone, From: from, Body: `Your NETMAX verification code is ${code}. It expires in 5 minutes.` });
  const response = await fetch(`https://api.twilio.com/2010-04-01/Accounts/${sid}/Messages.json`, {
    method: 'POST',
    headers: { Authorization: `Basic ${Buffer.from(`${sid}:${token}`).toString('base64')}`, 'Content-Type': 'application/x-www-form-urlencoded' },
    body,
  });
  if (!response.ok) throw new Error('SMS could not be delivered.');
}

exports.netmaxOtp = onRequest({
  region: REGION,
  cors: false,
  secrets: [netmaxOtpSecret, twilioAccountSid, twilioAuthToken, twilioFromNumber],
}, async (request, response) => {
  if (request.method !== 'POST') return json(response, 405, { message: 'POST required.' });
  try {
    const phone = normalizedPhone(request.body?.phone);
    const operation = request.path.replace(/^\//, '');
    if (operation === 'request') {
      if (!(await consumeRateLimit(request))) return json(response, 429, { message: 'Too many OTP requests. Please wait before trying again.' });
      const code = String(crypto.randomInt(0, 1_000_000)).padStart(6, '0');
      await sendTwilioOtp(phone, code);
      await db.doc(`netmaxOtp/${phoneKey(phone)}`).set({
        codeHash: otpHash(phone, code),
        expiresAtEpochMs: Date.now() + OTP_TTL_MS,
        attempts: 0,
        createdAt: admin.firestore.FieldValue.serverTimestamp(),
      });
      return json(response, 200, { ok: true });
    }
    if (operation === 'verify') {
      const code = String(request.body?.code || '');
      const ref = db.doc(`netmaxOtp/${phoneKey(phone)}`);
      const snapshot = await ref.get();
      const data = snapshot.data();
      if (!data || data.expiresAtEpochMs < Date.now() || data.attempts >= 5) return json(response, 401, { message: 'OTP expired or unavailable. Request a new code.' });
      if (!crypto.timingSafeEqual(Buffer.from(data.codeHash, 'hex'), Buffer.from(otpHash(phone, code), 'hex'))) {
        await ref.set({ attempts: admin.firestore.FieldValue.increment(1) }, { merge: true });
        return json(response, 401, { message: 'OTP is invalid.' });
      }
      await ref.delete();
      const uid = `netmax_phone_${phoneKey(phone).slice(0, 40)}`;
      try { await admin.auth().getUser(uid); } catch (_) { await admin.auth().createUser({ uid }); }
      const firebaseCustomToken = await admin.auth().createCustomToken(uid, { phoneVerified: true });
      return json(response, 200, { firebaseCustomToken });
    }
    return json(response, 404, { message: 'OTP route not found.' });
  } catch (error) {
    logger.error('NETMAX OTP error', error);
    return json(response, 400, { message: error.message || 'OTP request failed.' });
  }
});

exports.aggregateNetmaxMetric = onDocumentCreated({ region: REGION, document: 'users/{uid}/netmaxEvents/{eventId}' }, async (event) => {
  const name = String(event.data.data()?.name || 'unknown');
  const increments = {
    totalUsers: name === 'account_created' ? 1 : 0,
    activeStreams: name === 'playback_started' ? 1 : 0,
    downloadsQueued: name === 'download_queued' ? 1 : 0,
    favoritesSaved: name === 'favorite_saved' ? 1 : 0,
    playbackErrors: name === 'playback_error' ? 1 : 0,
  };
  if (Object.values(increments).every((value) => value === 0)) return;
  const patch = { updatedAt: admin.firestore.FieldValue.serverTimestamp() };
  Object.entries(increments).forEach(([key, value]) => { if (value) patch[key] = admin.firestore.FieldValue.increment(value); });
  await db.doc('netmaxMetrics/global').set(patch, { merge: true });
});

exports.adminNetmaxDashboard = onRequest({ region: REGION, cors: false }, async (request, response) => {
  if (request.method !== 'GET') return json(response, 405, { message: 'GET required.' });
  try {
    await requireSession(request);
    const [metrics, users] = await Promise.all([db.doc('netmaxMetrics/global').get(), admin.auth().listUsers(1000)]);
    return json(response, 200, { totalUsers: users.users.length, ...(metrics.data() || {}) });
  } catch (error) { return json(response, 401, { message: error.message || 'Unauthorized.' }); }
});

exports.adminNetmaxUsers = onRequest({ region: REGION, cors: false }, async (request, response) => {
  if (request.method !== 'POST') return json(response, 405, { message: 'POST required.' });
  try {
    const session = await requireSession(request);
    const operation = String(request.body?.operation || 'lookup');
    if (operation === 'lookup') {
      const email = String(request.body?.email || '').trim();
      if (!email) return json(response, 400, { message: 'Email is required.' });
      const user = await admin.auth().getUserByEmail(email);
      const profile = await db.doc(`users/${user.uid}`).get();
      return json(response, 200, { uid: user.uid, email: user.email || '', displayName: user.displayName || '', disabled: user.disabled, banned: Boolean(profile.data()?.banned), admin: Boolean(user.customClaims?.admin) });
    }
    if (operation === 'list') {
      const result = await admin.auth().listUsers(25, request.body?.pageToken || undefined);
      const profiles = await Promise.all(result.users.map((user) => db.doc(`users/${user.uid}`).get()));
      const users = result.users.map((user, index) => ({ uid: user.uid, email: user.email || '', displayName: user.displayName || '', disabled: user.disabled, banned: Boolean(profiles[index].data()?.banned), admin: Boolean(user.customClaims?.admin) }));
      return json(response, 200, { users, nextPageToken: result.pageToken || '' });
    }
    const uid = String(request.body?.uid || '');
    if (!uid) return json(response, 400, { message: 'uid is required.' });
    if (operation === 'ban' || operation === 'unban') {
      const banned = operation === 'ban';
      await admin.auth().updateUser(uid, { disabled: banned });
      await db.doc(`users/${uid}`).set({ banned, updatedAt: admin.firestore.FieldValue.serverTimestamp() }, { merge: true });
      await audit(session, banned ? 'user_banned' : 'user_unbanned', uid);
      return json(response, 200, { ok: true, banned });
    }
    if (operation === 'revoke_admin') {
      const user = await admin.auth().getUser(uid);
      await admin.auth().setCustomUserClaims(uid, { ...(user.customClaims || {}), admin: false });
      const sessions = await db.collection('netmaxAdminSessions').where('uid', '==', uid).get();
      await Promise.all(sessions.docs.map((document) => document.ref.delete()));
      await audit(session, 'admin_revoked', uid);
      return json(response, 200, { ok: true, admin: false });
    }
    if (operation === 'delete') {
      await admin.auth().deleteUser(uid);
      await db.recursiveDelete(db.doc(`users/${uid}`));
      await audit(session, 'user_deleted', uid);
      return json(response, 200, { ok: true, deleted: true });
    }
    return json(response, 400, { message: 'Unknown user operation.' });
  } catch (error) { return json(response, 401, { message: error.message || 'Unauthorized.' }); }
});


exports.adminNetmaxActivity = onRequest({ region: REGION, cors: false }, async (request, response) => {
  if (request.method !== 'GET') return json(response, 405, { message: 'GET required.' });
  try {
    await requireSession(request);
    const logs = await db.collection('netmaxAdminActivity').orderBy('createdAt', 'desc').limit(50).get();
    return json(response, 200, { logs: logs.docs.map((document) => ({ id: document.id, ...document.data(), createdAt: document.data().createdAt?.toMillis?.() || 0 })) });
  } catch (error) { return json(response, 401, { message: error.message || 'Unauthorized.' }); }
});
