# NETMAX Firebase backend setup

## Deploy

```bash
npm install -g firebase-tools
firebase login
firebase use YOUR_PROJECT_ID
cd firebase/functions && npm install && cd ../..
firebase deploy --only firestore:rules,storage,functions
```

## Required secret: admin password hash

Do **not** store an admin password in `local.properties`, GitHub, Android BuildConfig, or Firestore. Generate an scrypt value locally, then store it in Cloud Secret Manager/Firebase Functions environment as `NETMAX_ADMIN_PASSWORD_HASH`:

```bash
node -e "const c=require('crypto'); const s=c.randomBytes(16); const p=process.argv[1]; console.log('scrypt:'+s.toString('base64')+':'+c.scryptSync(p,s,64).toString('base64'))" 'YOUR_LONG_ADMIN_PASSWORD'
```

Store the returned value as a Firebase Functions secret:

```bash
firebase functions:secrets:set NETMAX_ADMIN_PASSWORD_HASH
```

Then deploy the functions.

## Android GitHub Secrets

| Secret | Value |
|---|---|
| `TMDB_API_KEY` | Your TMDB v3 metadata API key |
| `NETMAX_ADMIN_AUTH_URL` | `https://us-central1-PROJECT_ID.cloudfunctions.net/verifyNetmaxAdmin` |
| `NETMAX_PUBLIC_CONFIG_URL` | `https://us-central1-PROJECT_ID.cloudfunctions.net/publicNetmaxConfig` |

The public config is safe to read. It contains UI/app availability controls only; it must never expose an admin credential or unrestricted media URL.

## Native Android / GitHub GMS APK

The Android application ID is now `com.netmax.hub`. Because the debug flavor has
an Android suffix, register **both** Android apps in Firebase:

```text
com.netmax.hub
com.netmax.hub.debug
```

Download a `google-services.json` that includes both clients and put the full
JSON content in the GitHub Actions secret `GOOGLE_SERVICES_JSON`. Do not commit
the real JSON file. Run the manual **NETMAX Hub GMS APK** workflow to create a
Firebase-enabled debug APK.

## NETMAX FCM notifications

The GMS app registers the authenticated user's FCM device token at:

```text
users/{uid}.netmaxPushToken
```

Admins with the Firebase `admin` custom claim can create a Firestore job at:

```text
netmaxNotificationJobs/{jobId}
```

The deployed Functions deliver immediate queued jobs, or process scheduled jobs
in five-minute intervals. Never put FCM server credentials in GitHub or the APK.

## NETMAX Studio claim flow

1. Sign in to NETMAX with Firebase Auth.
2. Hold the NETMAX Home button for five seconds and complete the server-side
   admin password check.
3. `verifyNetmaxAdmin` verifies the Firebase ID token and grants that UID the
   Firebase custom claim `{ admin: true }`.
4. The Android client refreshes its ID token; Firestore and Storage rules then
   permit the protected Studio writes.

For revocation, use Firebase Admin SDK from a trusted environment:

```js
await admin.auth().setCustomUserClaims(uid, { admin: false });
```

## Extra GitHub Action secret

```text
NETMAX_ADMIN_CONFIG_URL=https://us-central1-PROJECT_ID.cloudfunctions.net/updateNetmaxConfig
```

## Google Sign-In

Enable **Google** in Firebase Authentication → Sign-in method. Add SHA-1/SHA-256
for both debug and release signing certificates in Firebase project settings,
then download a refreshed `google-services.json` containing the Android clients.

## Secure SMS OTP backend

The Android app calls these trusted Firebase Function routes:

```text
POST https://us-central1-PROJECT_ID.cloudfunctions.net/netmaxOtp/request
POST https://us-central1-PROJECT_ID.cloudfunctions.net/netmaxOtp/verify
```

Set `NETMAX_OTP_URL` in GitHub Actions to the base function URL:

```text
https://us-central1-PROJECT_ID.cloudfunctions.net/netmaxOtp
```

Required Firebase Function secrets:

```bash
firebase functions:secrets:set NETMAX_OTP_SECRET
firebase functions:secrets:set TWILIO_ACCOUNT_SID
firebase functions:secrets:set TWILIO_AUTH_TOKEN
firebase functions:secrets:set TWILIO_FROM_NUMBER
```

OTP codes are HMAC-hashed, expire after five minutes, have a five-attempt limit,
and are never written as plaintext to Firestore, GitHub, or the APK.

## Signed Release APK GitHub secrets

Use the manual **NETMAX Hub Signed Release APK** GitHub Action after adding:

```text
ANDROID_KEYSTORE_BASE64
STORE_PASSWORD
KEY_ALIAS
KEY_PASSWORD
GOOGLE_SERVICES_JSON
TMDB_API_KEY
NETMAX_ADMIN_AUTH_URL
NETMAX_PUBLIC_CONFIG_URL
NETMAX_ADMIN_CONFIG_URL
NETMAX_OTP_URL
```

Create the keystore locally; do not commit it:

```bash
keytool -genkeypair -v -keystore release.keystore -alias netmaxhub -keyalg RSA -keysize 4096 -validity 10000
base64 -w 0 release.keystore
```

## Admin analytics and user moderation endpoints

Add these GitHub Action secrets after deploying the Functions:

```text
NETMAX_ADMIN_DASHBOARD_URL=https://us-central1-PROJECT_ID.cloudfunctions.net/adminNetmaxDashboard
NETMAX_ADMIN_USERS_URL=https://us-central1-PROJECT_ID.cloudfunctions.net/adminNetmaxUsers
```

The Studio dashboard reads server-side NETMAX metrics. User management actions
are server-only and can look up, ban, unban, or delete Firebase accounts. A
valid short-lived NETMAX Studio session is required for every endpoint call.

## GitHub Firebase deploy workflow

The manual **Deploy NETMAX Firebase Backend** workflow deploys Firestore rules,
Storage rules and Functions. Add this GitHub secret first:

```text
FIREBASE_SERVICE_ACCOUNT
```

Its value is the full JSON of a restricted Firebase/Google Cloud deployment
service account. Do not commit this JSON. Function secrets such as OTP/Twilio
and the NETMAX admin password hash must still be created in Firebase Secret
Manager before deployment.

## Firebase-free signed FOSS release

If Firebase is intentionally postponed, use the manual **NETMAX Hub Signed FOSS
Release APK** workflow. See `docs/FOSS_RELEASE.md`. This creates a signed APK
without `google-services.json`; Firebase-dependent NETMAX cloud functions remain
inactive until the GMS build is configured.
