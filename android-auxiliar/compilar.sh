#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk_dir="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
: "${sdk_dir:?Defina ANDROID_HOME com o caminho do SDK Android}"
tools="$sdk_dir/build-tools/35.0.0"
platform="$sdk_dir/platforms/android-35/android.jar"
mkdir -p build/classes build/dex
mapfile -d '' sources < <(find src -name '*.java' -print0)
javac -encoding UTF-8 -source 8 -target 8 -classpath "$platform" -d build/classes "${sources[@]}"
mapfile -d '' classes < <(find build/classes -name '*.class' -print0)
"$tools/d8" --min-api 26 --lib "$platform" --output build/dex "${classes[@]}"
"$tools/aapt2" link -I "$platform" --manifest AndroidManifest.xml -o build/base.apk
(cd build/dex && zip -q ../base.apk classes.dex)
"$tools/zipalign" -f 4 build/base.apk build/alinhado.apk
keystore="${MEU_FINANCEIRO_TEST_KEYSTORE:-$PWD/build/teste.jks}"
if [[ ! -f "$keystore" ]]; then
  keytool -genkeypair -keystore "$keystore" -storepass android -keypass android \
    -alias androiddebugkey -dname 'CN=Meu Financeiro Android Teste' -keyalg RSA -keysize 2048 -validity 3650
fi
"$tools/apksigner" sign --ks "$keystore" --ks-pass pass:android --key-pass pass:android \
  --out build/Meu-Financeiro-Auxiliar.apk build/alinhado.apk
"$tools/apksigner" verify build/Meu-Financeiro-Auxiliar.apk
