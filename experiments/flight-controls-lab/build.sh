#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
if [[ -z "$SDK" ]]; then echo "Set ANDROID_SDK_ROOT to the Android SDK" >&2; exit 1; fi
BT="$SDK/build-tools/35.0.0"
JAR="$SDK/platforms/android-35/android.jar"
for thing in "$BT/aapt2" "$BT/d8" "$BT/zipalign" "$BT/apksigner" "$JAR"; do
  if [[ ! -e "$thing" ]]; then echo "Missing $thing; install platforms;android-35 and build-tools;35.0.0" >&2; exit 1; fi
done
mkdir -p build/classes build/dex
"$BT/aapt2" compile --dir res -o build/resources.zip
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml -A assets --min-sdk-version 24 --target-sdk-version 34 -o build/unsigned.apk build/resources.zip
find src -name '*.java' -print0 | xargs -0 javac -source 8 -target 8 -encoding UTF-8 -bootclasspath "$JAR" -d build/classes
mapfile -t CLASSES < <(find build/classes -name '*.class' | sort)
"$BT/d8" --lib "$JAR" --min-api 24 --output build/dex "${CLASSES[@]}"
(cd build/dex && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
# Only a demo key; keep local to each installation. Do not treat this as a release signing key.
if [[ ! -f build/demo.keystore ]]; then
  keytool -genkeypair -keystore build/demo.keystore -alias demo -storepass android -keypass android -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Keywi Flight Controls Demo" -noprompt
fi
"$BT/apksigner" sign --ks build/demo.keystore --ks-pass pass:android --key-pass pass:android --out build/Keywi-Flight-Controls-Lab.apk build/aligned.apk
"$BT/apksigner" verify --verbose build/Keywi-Flight-Controls-Lab.apk
"$BT/aapt2" dump badging build/Keywi-Flight-Controls-Lab.apk | sed -n '1,20p'
sha256sum build/Keywi-Flight-Controls-Lab.apk
