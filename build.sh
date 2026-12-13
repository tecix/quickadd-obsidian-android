#!/usr/bin/env bash
# Builds QuickAdd for Android (vn.ct.quickcapture) into a signed debug APK.
# Needs: aapt2, dx (dalvik-exchange), zipalign, apksigner (Ubuntu packages
# aapt zipalign apksigner dalvik-exchange) and a JDK; ANDROID_JAR must point to an
# API 34 android.jar (SDK platforms/android-34/android.jar, or Robolectric's
# android-all-14 jar from Maven Central).
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
SRC="$HERE/src"
OUT="${OUT:-$HERE/build}"
ANDROID_JAR="${ANDROID_JAR:?set ANDROID_JAR to an API 34 android.jar}"
KEYSTORE="${KEYSTORE:-$HERE/debug.keystore}"
rm -rf "$OUT"; mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

aapt2 compile --dir "$SRC/res" -o "$OUT/res.zip"
aapt2 link -I "$ANDROID_JAR" --manifest "$SRC/AndroidManifest.xml" \
  --java "$OUT/gen" --auto-add-overlay -o "$OUT/base.apk" "$OUT/res.zip"

javac -nowarn --release 8 -encoding UTF-8 \
  -classpath "$ANDROID_JAR" -d "$OUT/classes" \
  $(find "$SRC/java" "$OUT/gen" -name '*.java')

"${DX:-$(command -v dx || command -v dalvik-exchange)}" --dex --min-sdk-version=26 --output="$OUT/dex/classes.dex" "$OUT/classes"

cp "$OUT/base.apk" "$OUT/unaligned.apk"
(cd "$OUT/dex" && zip -q -X "$OUT/unaligned.apk" classes.dex)
zipalign -f -p 4 "$OUT/unaligned.apk" "$OUT/aligned.apk"

if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi
apksigner sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android \
  --min-sdk-version 26 --out "$OUT/QuickAdd.apk" "$OUT/aligned.apk"
apksigner verify --print-certs "$OUT/QuickAdd.apk" | head -3
echo "APK: $OUT/QuickAdd.apk"
