#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-$HOME/workspace/android-sdk}"
BT="$SDK/build-tools/34.0.0"
JAR="$SDK/platforms/android-34/android.jar"
rm -rf build && mkdir -p build/classes build/dex
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/unsigned.apk -I "$JAR" --manifest AndroidManifest.xml -A assets build/res.zip --min-sdk-version 24 --target-sdk-version 34
find src -name '*.java' > build/sources.txt
javac -encoding UTF-8 -source 17 -target 17 -cp "$JAR" -d build/classes @build/sources.txt
"$BT/d8" --lib "$JAR" --min-api 24 --output build/dex $(find build/classes -name '*.class')
cd build && zip -q unsigned.apk -j dex/classes.dex && cd ..
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
if [ ! -f debug.keystore ]; then
  keytool -genkeypair -keystore debug.keystore -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Luma,O=Mohamed,C=EG"
fi
"$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android --out Luma.apk build/aligned.apk
"$BT/apksigner" verify --verbose Luma.apk
"$BT/aapt2" dump badging Luma.apk | sed -n "1,8p"
ls -lh Luma.apk
