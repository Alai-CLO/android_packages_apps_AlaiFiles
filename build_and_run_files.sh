#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
LIGHTNING_DIR="/run/media/sathiya/data/LightningOS"
TOOLS_DIR="$LIGHTNING_DIR/lightningbrowser_build/tools"

export JAVA_HOME="${JAVA_HOME:-$TOOLS_DIR/jdk-17}"
export ANDROID_HOME="${ANDROID_HOME:-$TOOLS_DIR/android-sdk}"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"

BUILD_TOOLS="$ANDROID_HOME/build-tools/35.0.0"
if [[ ! -d "$BUILD_TOOLS" ]]; then
    BUILD_TOOLS="$(find "$ANDROID_HOME/build-tools" -maxdepth 1 -mindepth 1 -type d | sort -V | tail -n 1)"
fi
ZIPALIGN="$BUILD_TOOLS/zipalign"
APKSIGNER="$BUILD_TOOLS/apksigner"

KEY_DIR="/run/media/sathiya/data/priv-key/keys"
PK8="$KEY_DIR/platform.pk8"
PEM="$KEY_DIR/platform.x509.pem"

OUT_DIR="$SCRIPT_DIR/app/build/outputs/apk/release"
ALIGNED_APK="$OUT_DIR/AlaiFiles-release-aligned.apk"
SIGNED_APK="$OUT_DIR/AlaiFiles-release-signed.apk"

DEVICE_SERIAL="${1:-295c9ad0}"

echo "==> Building Alai Files release APK..."
cd "$SCRIPT_DIR"
./gradlew assembleRelease </dev/null

if [[ -f "$OUT_DIR/app-release-unsigned.apk" ]]; then
    RAW_APK="$OUT_DIR/app-release-unsigned.apk"
elif [[ -f "$OUT_DIR/app-release.apk" ]]; then
    RAW_APK="$OUT_DIR/app-release.apk"
else
    echo "Error: Could not find built release APK in $OUT_DIR" >&2
    exit 1
fi

echo "==> Aligning APK..."
"$ZIPALIGN" -f 4 "$RAW_APK" "$ALIGNED_APK"

echo "==> Signing APK with platform keys..."
"$APKSIGNER" sign \
    --key "$PK8" \
    --cert "$PEM" \
    --out "$SIGNED_APK" \
    "$ALIGNED_APK"

echo "==> Signed APK: $SIGNED_APK"

if adb get-state >/dev/null 2>&1 || adb -s "$DEVICE_SERIAL" get-state >/dev/null 2>&1; then
    TARGET_FLAG=()
    if adb -s "$DEVICE_SERIAL" get-state >/dev/null 2>&1; then
        TARGET_FLAG=(-s "$DEVICE_SERIAL")
    fi
    echo "==> Installing APK on device..."
    adb "${TARGET_FLAG[@]}" install -r --no-incremental "$SIGNED_APK"
    echo "==> Launching Alai Files..."
    adb "${TARGET_FLAG[@]}" shell am start -n org.lunaris.files/org.lunaris.files.filelist.FileListActivity
else
    echo "==> No adb device connected; skipping install."
fi

echo "==> Done: $SIGNED_APK"
