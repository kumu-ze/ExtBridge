#!/usr/bin/env bash
# Linux, Java 21, official Android SDK platform 37.0 + build tools 37.0.0.
set -euo pipefail
: "${ANDROID_HOME:?Set ANDROID_HOME}" "${PANEL_KEYSTORE:?Set PANEL_KEYSTORE to your own PKCS12 key}" "${PANEL_STOREPASS:?Set PANEL_STOREPASS}"
# Use one local JDK for Gradle and daemon javac; staging needs no auto-download plugin.
: "${JAVA_HOME:?Set JAVA_HOME to a JDK 21 installation}"
if [[ ! $("$JAVA_HOME/bin/javac" -version 2>&1) =~ ^javac[[:space:]]21([.+-]|$) ]]; then
    echo "The fork build requires JDK 21 in JAVA_HOME" >&2
    exit 1
fi
export PATH="$JAVA_HOME/bin:$PATH"
PACKAGE=com.kumuze.extbridge.helper
if [[ "${PANEL_TEST_SIDE_BY_SIDE:-0}" == 1 ]]; then
    PACKAGE=com.kumuze.extbridge.v2.helper
fi
ROOT=$(cd "$(dirname "$0")/.." && pwd)
OUT=${PANEL_OUTPUT_DIR:-"$ROOT/build/panel"}; mkdir -p "$OUT"; OUT=$(cd "$OUT" && pwd)
KEY=$(realpath "$PANEL_KEYSTORE")
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT
PIN=$(keytool -exportcert -alias extbridge -keystore "$KEY" -storepass:env PANEL_STOREPASS | sha256sum | cut -d' ' -f1)
python3 "$ROOT/tools/prepare-panel-fork.py" "$ROOT" "$TMP/src" "$PIN"
cd "$TMP/src"
BT="$ANDROID_HOME/build-tools/37.0.0"; PLATFORM="$ANDROID_HOME/platforms/android-37.0/android.jar"
mkdir -p build/bridge_classes helper/assets
javac --release 11 -encoding UTF-8 -cp "$PLATFORM" -d build/bridge_classes bridge/src/com/extbridge/daemon/*.java
jar cf build/daemon-classes.jar -C build/bridge_classes .
"$BT/d8" --min-api 30 --lib "$PLATFORM" --output helper/assets/extbridge.jar build/daemon-classes.jar
# Package this build with the *same key* whose certificate was pinned into the daemon.
# Key and password are never stored in the staging tree or included in the APK.
EXTBRIDGE_KEYSTORE="$KEY" EXTBRIDGE_KEYSTORE_PASS="$PANEL_STOREPASS" "${PANEL_GRADLE:-./gradlew}" :helper:assembleRelease --console=plain "$@"
APK=$(find helper/build/outputs/apk/release -name '*.apk' | head -1); test -n "$APK"
"$BT/apksigner" verify --verbose --print-certs "$APK" | tee "$OUT/signer.txt"
grep -Fqi "$PIN" "$OUT/signer.txt"
"$BT/aapt" dump badging "$APK" | grep -F "package: name='$PACKAGE'"
test "$(unzip -p "$APK" assets/extbridge.jar | sha256sum | cut -d' ' -f1)" = "$(sha256sum helper/assets/extbridge.jar | cut -d' ' -f1)"
cp "$APK" "$OUT/ExtBridge-3.5.6-konon.panel.2.apk"
cp start_extbridge.sh "$OUT/start_konon_extbridge.sh"
(cd "$OUT" && sha256sum ExtBridge-3.5.6-konon.panel.2.apk > SHA256SUMS)
