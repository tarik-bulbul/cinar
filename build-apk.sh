#!/usr/bin/env bash
set -euo pipefail
project_dir="$(cd "$(dirname "$0")" && pwd)"
build_tools_dir="${ANDROID_BUILD_TOOLS:-${ANDROID_SDK_ROOT:?Set ANDROID_SDK_ROOT}/build-tools/35.0.0}"
platform_jar="${ANDROID_PLATFORM_JAR:-${ANDROID_SDK_ROOT:?Set ANDROID_SDK_ROOT}/platforms/android-35/android.jar}"
build_dir="$project_dir/build/manual"
mkdir -p "$build_dir/classes" "$build_dir/dex" "$project_dir/signing"
java com.sun.tools.javac.Main -encoding UTF-8 -source 8 -target 8 -bootclasspath "$build_tools_dir/core-lambda-stubs.jar:$platform_jar" -d "$build_dir/classes" "$project_dir/app/src/main/java/org/organikatolye/offline/MainActivity.java"
"$build_tools_dir/aapt2" compile --dir "$project_dir/app/src/main/res" -o "$build_dir/resources.zip"
"$build_tools_dir/aapt2" link -o "$build_dir/base.apk" -I "$platform_jar" --manifest "$project_dir/app/src/main/AndroidManifest.xml" -R "$build_dir/resources.zip" --auto-add-overlay -A "$project_dir/app/src/main/assets" --min-sdk-version 26 --target-sdk-version 35
python3 - "$build_dir" <<'PY'
import sys,zipfile,pathlib
b=pathlib.Path(sys.argv[1])
with zipfile.ZipFile(b/'classes.zip','w') as z:
 for p in (b/'classes').rglob('*.class'):z.write(p,p.relative_to(b/'classes').as_posix())
PY
java -cp "$build_tools_dir/lib/d8.jar" com.android.tools.r8.D8 --lib "$platform_jar" --min-api 26 --output "$build_dir/dex" "$build_dir/classes.zip"
python3 - "$build_dir" <<'PY'
import sys,zipfile,pathlib
b=pathlib.Path(sys.argv[1])
with zipfile.ZipFile(b/'base.apk','a') as z:
 for p in (b/'dex').glob('*.dex'):z.write(p,p.name)
PY
"$build_tools_dir/zipalign" -f -p 4 "$build_dir/base.apk" "$build_dir/aligned.apk"
if [ ! -f "$project_dir/signing/organik-atolye.p12" ]; then
 keytool -genkeypair -keystore "$project_dir/signing/organik-atolye.p12" -storepass "$ORGANIK_KEY_PASS" -keypass "$ORGANIK_KEY_PASS" -alias organik -keyalg RSA -keysize 2048 -validity 10000 -storetype PKCS12 -dname "CN=Organik Atolye, O=Personal Learning, C=TR"
fi
java -jar "$build_tools_dir/lib/apksigner.jar" sign --ks "$project_dir/signing/organik-atolye.p12" --ks-pass env:ORGANIK_KEY_PASS --key-pass env:ORGANIK_KEY_PASS --v1-signing-enabled false --out "$project_dir/build/Organik_Atolye_1.5.apk" "$build_dir/aligned.apk"
java -jar "$build_tools_dir/lib/apksigner.jar" verify --verbose "$project_dir/build/Organik_Atolye_1.5.apk"
echo "APK ready: $project_dir/build/Organik_Atolye_1.5.apk"
