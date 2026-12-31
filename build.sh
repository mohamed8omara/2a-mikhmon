#!/usr/bin/env bash
# Builds the APK and refuses to hand one over unless it carries the 2A Hotspot
# certificate (keystore/fingerprint.txt). Run ./keystore/restore.sh first when the
# keystore is not on this machine yet.
#
#   ./build.sh                 # debug APK
#   ./build.sh :app:assembleRelease
set -euo pipefail
cd "$(dirname "$0")"

want="42:0F:A8:DA:87:AC:D4:96:5C:6C:33:39:6E:8A:7E:93:88:F5:74:DA:5E:69:75:6C:70:0C:F1:F5:71:C4:4C:EF"
task="${1:-:app:assembleDebug}"

if [ ! -f keystore/2a-debug.jks ]; then
  echo "build.sh: no keystore here yet — restoring from Instinct Vault" >&2
  ./keystore/restore.sh
fi

gradle="${GRADLE:-gradle}"
"$gradle" --no-daemon "$task"

apk="app/build/outputs/apk/debug/app-debug.apk"
[ -f "$apk" ] || { echo "build.sh: $apk missing" >&2; exit 4; }

apksigner="${APKSIGNER:-${ANDROID_HOME:-/nonexistent}/build-tools/33.0.2/apksigner}"
[ -x "$apksigner" ] || apksigner="$(command -v apksigner || true)"
[ -n "$apksigner" ] || { echo "build.sh: apksigner not found" >&2; exit 5; }

# apksigner prints the digest as bare lowercase hex; fingerprint.txt uses colons
norm() { tr -d ':' | tr '[:lower:]' '[:upper:]'; }
got="$("$apksigner" verify --print-certs "$apk" 2>/dev/null \
  | awk -F': ' '/certificate SHA-256 digest/{print $2; exit}' | norm)"
want_norm="$(printf '%s' "$want" | norm)"
if [ "$got" != "$want_norm" ]; then
  echo "build.sh: WRONG SIGNING KEY" >&2
  echo "  expected $want" >&2
  echo "  got      $got" >&2
  exit 6
fi

echo "build.sh: ok — signed with the 2A Hotspot key"
sha256sum "$apk"
ls -l "$apk"
