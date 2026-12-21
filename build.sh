#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-$HOME/workspace/android-sdk}"
BT="$SDK/build-tools/34.0.0"
JAR="$SDK/platforms/android-34/android.jar"
rm -rf build && mkdir -p build/classes build/dex build/gen
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/unsigned.apk -I "$JAR" --manifest AndroidManifest.xml -A assets --java build/gen build/res.zip --min-sdk-version 24 --target-sdk-version 34
find src build/gen -name '*.java' > build/sources.txt
javac -encoding UTF-8 -source 17 -target 17 -cp "$JAR" -d build/classes @build/sources.txt
find build/classes -name '*.class' -print0 | xargs -0 "$BT/d8" --lib "$JAR" --min-api 24 --output build/dex
cd build && zip -q unsigned.apk -j dex/classes.dex && cd ..
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
if [ ! -f debug.keystore ]; then
  echo "ERROR: debug.keystore is missing. Refusing to mint a new signing key:" >&2
  echo "a different key would break in-app updates for every installed Glom." >&2
  echo "Restore the original debug.keystore and build again." >&2
  exit 1
fi
"$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android --out Glom.apk build/aligned.apk
"$BT/apksigner" verify --verbose Glom.apk
"$BT/aapt2" dump badging Glom.apk | sed -n "1,8p"
ls -lh Glom.apk
