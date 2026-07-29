#!/usr/bin/env bash
# Generates a local Android release keystore for NETMAX Hub.
# Do NOT commit the produced keystore or the generated secret file.
set -euo pipefail

KEYSTORE_PATH="${1:-release.keystore}"
ALIAS="${2:-netmaxhub}"

if ! command -v keytool >/dev/null 2>&1; then
  echo "keytool was not found. Install a JDK 21 distribution first." >&2
  exit 1
fi
if [ -e "$KEYSTORE_PATH" ]; then
  echo "Refusing to overwrite existing keystore: $KEYSTORE_PATH" >&2
  exit 1
fi

echo "Creating NETMAX Hub release keystore: $KEYSTORE_PATH"
echo "Choose and securely store the passwords requested by keytool."
keytool -genkeypair -v \
  -keystore "$KEYSTORE_PATH" \
  -alias "$ALIAS" \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000

echo
printf 'ANDROID_KEYSTORE_BASE64 (copy this into GitHub Secret):\n'
base64 -w 0 "$KEYSTORE_PATH"
echo
echo "GitHub secrets also needed: STORE_PASSWORD, KEY_ALIAS=$ALIAS, KEY_PASSWORD"
