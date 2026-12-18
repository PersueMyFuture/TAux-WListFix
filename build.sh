#!/usr/bin/env bash
# Build TAux-WListFix LSPosed module APK without Gradle.
set -e
SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
BT="$SDK/build-tools/34.0.0"
export PATH="$BT:$PATH"
AJ="$SDK/platforms/android-35/android.jar"
XAPI="${XPOSED_API:-$HOME/.gradle/caches/modules-2/files-2.1/de.robv.android.xposed/api/82/35866b507b360d4789ff389ad7386b6e8bbf6cc4/api-82.jar}"
KS="${KEYSTORE:-$HOME/.android/debug.keystore}"
OUT="${1:-aux-whitelist-fix.apk}"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/classes" "$TMP/res"
javac -source 8 -target 8 -cp "$AJ:$XAPI" -d "$TMP/classes" app/src/main/java/org/telegram/auxwhitelistfix/MainHook.java
d8 --lib "$AJ" --output "$TMP" "$TMP/classes/org/telegram/auxwhitelistfix/MainHook.class"
aapt2 link -I "$AJ" --manifest app/src/main/AndroidManifest.xml -A app/src/main/assets -o "$TMP/base.apk"
python3 - "$TMP/base.apk" "$TMP/classes.dex" "$TMP/unsigned.apk" <<'PY'
import sys, zipfile
z = zipfile.ZipFile(sys.argv[1]); out = zipfile.ZipFile(sys.argv[3], 'w')
for it in z.infolist():
    out.writestr(it, z.read(it.filename))
out.write(sys.argv[2], 'classes.dex'); out.close()
PY
zipalign -f 4 "$TMP/unsigned.apk" "$TMP/aligned.apk"
apksigner sign --ks "$KS" --ks-pass pass:android --key-pass pass:android --ks-key-alias androiddebugkey --out "$OUT" "$TMP/aligned.apk"
echo "Built $OUT"
