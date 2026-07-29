# NETMAX Hub FOSS signed release

Use this release path when Firebase/GMS is intentionally not configured yet.

## 1. Generate the keystore locally

```bash
./scripts/generate_netmax_keystore.sh release.keystore netmaxhub
```

Do not commit `release.keystore`. Store it offline safely. The script prints the
Base64 value for the `ANDROID_KEYSTORE_BASE64` GitHub secret.

## 2. Add GitHub secrets

Required to sign an APK:

```text
ANDROID_KEYSTORE_BASE64
STORE_PASSWORD
KEY_ALIAS
KEY_PASSWORD
```

Recommended for live TMDB content:

```text
TMDB_API_KEY
```

## 3. Run GitHub Actions

```text
Actions → NETMAX Hub Signed FOSS Release APK → Run workflow
```

This produces a signed installable APK. It does not require
`google-services.json`.

## FOSS limitation

The FOSS APK preserves local NETMAX/Echoora functionality but does not enable
Firebase-dependent services: Firebase email/Google/OTP login, Firestore sync,
FCM push, cloud banners, Storage upload and cloud admin writes. Use the GMS
release workflow later after Firebase Android configuration is supplied.
