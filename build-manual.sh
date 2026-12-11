#!/bin/bash
# Build APK khong dung Gradle (Gradle daemon khong noi duoc voi client trong sandbox hien tai).
set -e
export JAVA_HOME=$HOME/jdk-21
export PATH=$JAVA_HOME/bin:$PATH
SDK=$HOME/Android/Sdk
BT=$SDK/build-tools/35.0.0
SRC=$PWD
OUT=$SRC/build-manual
rm -rf "$OUT"
mkdir -p "$OUT/obj" "$OUT/dex" "$OUT/apk" "$OUT/res-flat"

# 1. Bien dich resource -> R.java + apk chua ky (chua co code)
"$BT/aapt2" compile --dir "$SRC/app/src/main/res" -o "$OUT/res-flat/res.zip"
"$BT/aapt2" link -o "$OUT/apk-unsigned.apk" \
  -I "$SDK/platforms/android-35/android.jar" \
  --manifest "$SRC/app/src/main/AndroidManifest.xml" \
  --java "$OUT/obj" \
  --min-sdk-version 24 --target-sdk-version 28 \
  --version-code 1 --version-name 1.0 \
  "$OUT/res-flat/res.zip" \
  --auto-add-overlay

# 2. Bien dich Java (nguon app + R.java) voi android.jar + jsch
find "$SRC/app/src/main/java" -name "*.java" > "$OUT/sources.txt"
echo "$OUT/obj/vn/duyola/vutunnelphone/R.java" >> "$OUT/sources.txt"
mkdir -p "$OUT/classes"
javac -source 8 -target 8 -nowarn \
  -cp "$SDK/platforms/android-35/android.jar:$SRC/app/libs/jsch-0.1.55.jar" \
  -d "$OUT/classes" @"$OUT/sources.txt"

# 3. Dex (app classes + jsch) - d8 can jar truoc
(cd "$OUT/classes" && jar --create --file "$OUT/app-classes.jar" .)
"$BT/d8" --output "$OUT/dex" --lib "$SDK/platforms/android-35/android.jar" \
  --min-api 24 "$OUT/app-classes.jar" "$SRC/app/libs/jsch-0.1.55.jar"

# 4. Dong goi dex vao apk
cd "$OUT/dex"
zip -q -r "$OUT/apk-unsigned.apk" classes.dex
cd "$SRC"

# 5. Zipalign + ky debug (tao keystore neu chua co)
if [ ! -f "$HOME/.android/debug.keystore" ]; then
  mkdir -p "$HOME/.android"
  keytool -genkeypair -v -keystore "$HOME/.android/debug.keystore" -storepass android \
    -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" -noprompt
fi
"$BT/zipalign" -f 4 "$OUT/apk-unsigned.apk" "$OUT/apk-aligned.apk"
"$BT/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android \
  --key-pass pass:android --ks-key-alias androiddebugkey \
  --out "$OUT/vu-tunnel-phone-v1.0-debug.apk" "$OUT/apk-aligned.apk"
"$BT/apksigner" verify --verbose "$OUT/vu-tunnel-phone-v1.0-debug.apk"
ls -lh "$OUT/vu-tunnel-phone-v1.0-debug.apk"
