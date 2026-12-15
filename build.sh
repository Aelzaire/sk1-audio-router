#!/bin/bash
# Builds and signs AudioRouter.apk without Gradle.
#
# Needs: JDK 17+, Android build-tools 35+ (aapt2, d8, zipalign, apksigner)
# and an android-34 platform android.jar.
#
#   BUILD_TOOLS=~/Android/Sdk/build-tools/35.0.0 \
#   ANDROID_JAR=~/Android/Sdk/platforms/android-34/android.jar \
#   KEYSTORE=~/keys/audiorouter.keystore KEYSTORE_PASS=... KEY_ALIAS=router \
#   ./build.sh
#
# Signing keys are NOT in this repo. Updates only install over an existing copy
# when they're signed with the same key, so keep yours somewhere safe. If
# KEYSTORE doesn't exist, a new key is generated there (a build signed with a
# new key needs the old app uninstalled first).
set -euo pipefail
cd "$(dirname "$0")"

: "${BUILD_TOOLS:?Set BUILD_TOOLS to an Android build-tools folder (35 or newer)}"
: "${ANDROID_JAR:?Set ANDROID_JAR to platforms/android-34/android.jar}"
: "${KEYSTORE:=release.keystore}"
: "${KEYSTORE_PASS:?Set KEYSTORE_PASS}"
: "${KEY_ALIAS:=router}"

VERSION_CODE=$(sed -n 's/.*android:versionCode="\([0-9]*\)".*/\1/p' AndroidManifest.xml)
VERSION_NAME=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' AndroidManifest.xml)

rm -rf build && mkdir -p build/res build/gen build/classes build/dex

"$BUILD_TOOLS/aapt2" compile --dir res -o build/res/res.zip
"$BUILD_TOOLS/aapt2" link -I "$ANDROID_JAR" --manifest AndroidManifest.xml \
    --min-sdk-version 26 --target-sdk-version 34 \
    --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
    --java build/gen -o build/unsigned.apk build/res/res.zip

javac -nowarn --release 8 -classpath "$ANDROID_JAR" \
    -d build/classes $(find src build/gen -name '*.java')

"$BUILD_TOOLS/d8" --release --min-api 26 --lib "$ANDROID_JAR" \
    --output build/dex $(find build/classes -name '*.class')
(cd build/dex && zip -q ../unsigned.apk classes.dex)

"$BUILD_TOOLS/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk

if [ ! -f "$KEYSTORE" ]; then
  echo "No keystore at $KEYSTORE, generating a new signing key there."
  keytool -genkeypair -keystore "$KEYSTORE" -storepass "$KEYSTORE_PASS" -keypass "$KEYSTORE_PASS" \
    -alias "$KEY_ALIAS" -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Audio Router"
fi
"$BUILD_TOOLS/apksigner" sign --ks "$KEYSTORE" --ks-key-alias "$KEY_ALIAS" \
    --ks-pass env:KEYSTORE_PASS --key-pass env:KEYSTORE_PASS \
    --out AudioRouter.apk build/aligned.apk

echo "Built AudioRouter.apk (v$VERSION_NAME, code $VERSION_CODE)"
