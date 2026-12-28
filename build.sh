#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME="$PWD/tools/jdk"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="$PWD/tools/android-sdk"
BT="$SDK/build-tools/34.0.0"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
BUILD="$PWD/build"
rm -rf "$BUILD"
mkdir -p "$BUILD/gen" "$BUILD/classes" "$BUILD/dex"

echo "== aapt2 compile =="
"$BT/aapt2" compile --dir app-src/res -o "$BUILD/res.zip"

echo "== aapt2 link =="
"$BT/aapt2" link -I "$ANDROID_JAR" \
  --manifest app-src/AndroidManifest.xml \
  -A app-src/assets \
  --java "$BUILD/gen" \
  -o "$BUILD/unsigned.apk" \
  "$BUILD/res.zip"

echo "== javac =="
find app-src/src "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
javac -J-Xmx256m -encoding UTF-8 -source 8 -target 8 -classpath "$ANDROID_JAR" \
  -d "$BUILD/classes" @"$BUILD/sources.txt"

echo "== d8 =="
(cd "$BUILD/classes" && jar cf "$BUILD/classes.jar" .)
JAVA_OPTS="-Xmx384m" "$BT/d8" --lib "$ANDROID_JAR" --min-api 28 \
  --output "$BUILD/dex" "$BUILD/classes.jar"

echo "== package dex =="
(cd "$BUILD/dex" && zip -q "$BUILD/unsigned.apk" classes.dex)

echo "== keystore =="
if [ ! -f estte-release.keystore ]; then
  PASS=$(head -c 24 /dev/urandom | base64 | tr -d '/+=' | head -c 24)
  printf '%s' "$PASS" > keystore-password.txt
  chmod 600 keystore-password.txt
  keytool -genkeypair -keystore estte-release.keystore -alias estte \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$PASS" -keypass "$PASS" \
    -dname "CN=Estte Browser, O=Bagas, C=ID" >/dev/null 2>&1
fi
PASS=$(cat keystore-password.txt)

echo "== zipalign + sign =="
"$BT/zipalign" -f 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"
JAVA_OPTS="-Xmx256m" "$BT/apksigner" sign \
  --ks estte-release.keystore --ks-key-alias estte \
  --ks-pass "pass:$PASS" --key-pass "pass:$PASS" \
  --out EstteBrowser.apk "$BUILD/aligned.apk"

echo "== verify =="
JAVA_OPTS="-Xmx256m" "$BT/apksigner" verify --verbose --print-certs EstteBrowser.apk
"$BT/zipalign" -c 4 EstteBrowser.apk && echo "zipalign OK"
"$BT/aapt2" dump badging EstteBrowser.apk | sed -n '1,8p'
"$BT/aapt2" dump permissions EstteBrowser.apk
ls -lh EstteBrowser.apk
sha256sum EstteBrowser.apk
