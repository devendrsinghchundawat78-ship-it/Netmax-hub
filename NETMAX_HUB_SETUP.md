# NETMAX Hub — repository handoff

This project is based on the existing Echoora Android/Kotlin project and adds NETMAX as an isolated module. Echoora music source/data/player directories were not deleted.

## Push to the repository

```bash
git remote add origin https://github.com/devendrsinghchundawat78-ship-it/Netmax-hub.git
git branch -M main
git add .
git commit -m "NETMAX Hub: Echoora music + OTT platform"
git push -u origin main
```

Authenticate through `gh auth login`, GitHub Desktop, or browser-based Git Credential Manager. Do not paste a GitHub PAT into chat or commit it into the repository.

## Build workflows

- **Echoora + NETMAX APK**: FOSS debug APK
- **NETMAX Hub Signed FOSS Release APK**: signed Firebase-free release
- **NETMAX Hub GMS APK**: Firebase-enabled debug build, needs `google-services.json`
- **NETMAX Hub Signed Release APK**: signed Firebase-enabled release
- **Deploy NETMAX Firebase Backend**: Firestore/Storage/Functions deployment

See:

```text
docs/FOSS_RELEASE.md
firebase/README.md
scripts/generate_netmax_keystore.sh
```

## Minimum GitHub Secrets for signed FOSS release

```text
ANDROID_KEYSTORE_BASE64
STORE_PASSWORD
KEY_ALIAS
KEY_PASSWORD
TMDB_API_KEY
```

## Never commit

```text
local.properties
google-services.json
release.keystore
Firebase Admin service account JSON
GitHub PAT
Firebase/Twilio secret values
```
