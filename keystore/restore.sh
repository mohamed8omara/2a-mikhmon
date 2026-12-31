#!/usr/bin/env bash
# Writes keystore/2a-debug.jks from the base64 copy kept in Instinct Vault, checks that
# the certificate fingerprint is the expected one, and writes keystore/keystore.properties
# so Gradle can sign. Nothing secret is ever committed: .gitignore drops both files.
#
# Usage:
#   A2_KEYSTORE_B64="<base64 of the .jks>" A2_STORE_PASSWORD="<store pass>" ./keystore/restore.sh
#   A2_KEYSTORE_FILE=/tmp/2a-debug.b64   A2_STORE_PASSWORD="..."        ./keystore/restore.sh
#   A2_KEY_PASSWORD defaults to the store password.
set -euo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
out="$here/2a-debug.jks"
props="$here/keystore.properties"
want="42:0F:A8:DA:87:AC:D4:96:5C:6C:33:39:6E:8A:7E:93:88:F5:74:DA:5E:69:75:6C:70:0C:F1:F5:71:C4:4C:EF"

b64="${A2_KEYSTORE_B64:-}"
if [ -z "$b64" ] && [ -n "${A2_KEYSTORE_FILE:-}" ]; then
  b64="$(tr -d '\r\n ' < "$A2_KEYSTORE_FILE")"
fi
if [ -z "$b64" ]; then
  echo "restore.sh: set A2_KEYSTORE_B64 or A2_KEYSTORE_FILE (the base64 copy from Instinct Vault)" >&2
  exit 2
fi
if [ -z "${A2_STORE_PASSWORD:-}" ]; then
  echo "restore.sh: set A2_STORE_PASSWORD (vault entry \"2A Hotspot keystore passphrase\")" >&2
  exit 2
fi

umask 077
printf '%s' "$b64" | base64 -d > "$out"
chmod 600 "$out"

cat > "$props" <<PROPS
RELEASE_STORE_FILE=keystore/2a-debug.jks
RELEASE_STORE_PASSWORD=$A2_STORE_PASSWORD
RELEASE_KEY_ALIAS=2a
RELEASE_KEY_PASSWORD=${A2_KEY_PASSWORD:-$A2_STORE_PASSWORD}
PROPS
chmod 600 "$props"

keytool="${JAVA_HOME:+$JAVA_HOME/bin/}keytool"
got="$("$keytool" -list -v -keystore "$out" -storepass "$A2_STORE_PASSWORD" 2>/dev/null \
  | awk -F': ' '/SHA256:/{print $2; exit}')"
if [ "$got" != "$want" ]; then
  echo "restore.sh: certificate fingerprint mismatch" >&2
  echo "  expected $want" >&2
  echo "  got      $got" >&2
  exit 3
fi
echo "restore.sh: keystore restored, fingerprint ok"
