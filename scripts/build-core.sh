#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
REPO_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
CORE_DIR="$(cd "${CHAKA_CORE_DIR:-$REPO_DIR/../chaka-core}" && pwd)"
OUT_DIR="$REPO_DIR/app/libs"
OUT_AAR="$OUT_DIR/ChakaCore.aar"
VERSION="${CHAKA_VERSION:-0.1.1}"
X_MOBILE_VER="v0.0.0-20250606033058-a2a15c67f36f"
NDK_VER="27.2.12479018"

export GOTOOLCHAIN="${GOTOOLCHAIN:-local}"
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}"
if [[ -z "${ANDROID_NDK_HOME:-}" && -d "$ANDROID_HOME/ndk/$NDK_VER" ]]; then
  export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/$NDK_VER"
fi
export PATH="$(go env GOPATH)/bin:$PATH"

MAJOR_MINOR="${VERSION%.*}"
CORE_VER_RE="${MAJOR_MINOR//./\\.}\\.[0-9]+"
grep -qE "CoreVersion[[:space:]]*=[[:space:]]*\"${CORE_VER_RE}\"" "$CORE_DIR/engine/engine.go" || {
  echo "chaka-core CoreVersion is not compatible with ${MAJOR_MINOR}.x" >&2
  exit 1
}
grep -qE "ClientVersion[[:space:]]*=[[:space:]]*\"${CORE_VER_RE}\"" "$CORE_DIR/sub/client.go" || {
  echo "chaka-core ClientVersion is not compatible with ${MAJOR_MINOR}.x" >&2
  exit 1
}

if ! command -v gomobile >/dev/null 2>&1 || ! command -v gobind >/dev/null 2>&1; then
  echo "==> Installing gomobile & gobind (${X_MOBILE_VER})..."
  go install "golang.org/x/mobile/cmd/gomobile@${X_MOBILE_VER}"
  go install "golang.org/x/mobile/cmd/gobind@${X_MOBILE_VER}"
fi

mkdir -p "$OUT_DIR"
rm -f "$OUT_AAR"

echo "==> Building ChakaCore.aar (with_gvisor,cmfa, android/arm64 + android/amd64)..."
(
  cd "$CORE_DIR"
  gomobile bind -v \
    -target=android/arm64,android/amd64 \
    -androidapi 26 \
    -tags with_gvisor,cmfa \
    -trimpath \
    -ldflags="-s -w" \
    -o "$OUT_AAR" \
    ./mobile
)

echo "==> Verifying ChakaCore.aar contents..."
for entry in "jni/arm64-v8a/libgojni.so" "jni/x86_64/libgojni.so" "classes.jar"; do
  unzip -l "$OUT_AAR" | grep -q "$entry" || {
    echo "Missing required entry in ChakaCore.aar: $entry" >&2
    exit 1
  }
done
ls -lh "$OUT_AAR"
