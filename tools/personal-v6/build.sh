#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 3 ]]; then
    echo "Usage: bash build.sh original-v6.apk apktool-2.12.1.jar output.apk" >&2
    exit 2
fi
source_apk=$(realpath "$1")
apktool=$(realpath "$2")
out=$(realpath -m "$3")
[[ "$out" != "$source_apk" && ! -e "$out" ]] || { echo "Choose a new destination" >&2; exit 1; }
kit=$(cd "$(dirname "$0")" && pwd)
export PATH="${ANDROID_HOME:?}/build-tools/37.0.0:$PATH"
for tool in java javac d8 zipalign apksigner python3 keytool; do command -v "$tool" >/dev/null; done
keystore=$(realpath -m "${PERSONAL_KEYSTORE:-$HOME/.android/personal-test.jks}")
work=$(mktemp -d)
echo "Build directory: $work"
cd "$work"
python3 "$kit/base.py" "$source_apk" "$apktool"
java -Xmx2g -jar "$apktool" d -r -j 4 -o smali selected.apk
# This placeholder let apktool decode a noncontiguous list of DEX files.
mv smali/smali placeholder
python3 "$kit/geometry.py"
for area in dock wall ui splat search drawer home folders personalize; do python3 -B "$kit/$area/apply.py" smali; done
for patch in wall/studio dock/render dock/redirect home/conflicts dock/picker dock/pill dock/pill_layout folders/options folders/large folders/radial dock/tabs folders/art folders/dynamic folders/closing folders/backup folders/editor folders/quick wall/gallery wall/adjust wall/library wall/navigation wall/performance home/widget_updates folders/nested_model folders/nested folders/large_drop home/double_tap home/tap_menu home/swipe home/glance home/stack home/stack_pager home/stack_deck home/slider ui/transitions; do python3 -B "$kit/$patch.py" smali; done
bash "$kit/compile.sh" "$work"
java -Xmx2g -jar "$apktool" b --api-level 26 -j 4 -o selected-rebuilt.apk smali
python3 -B "$kit/package.py" "$source_apk"
zipalign -P 16 4 unsigned.apk aligned.apk
if [[ ! -f "$keystore" ]]; then
    mkdir -p "$(dirname "$keystore")"
    keytool -genkeypair -keystore "$keystore" -alias androiddebugkey -keyalg RSA -keysize 2048 \
        -storepass android -keypass android -validity 3650 -dname 'CN=Android Debug,O=Android,C=US'
fi
apksigner sign --ks "$keystore" --ks-pass pass:android --v4-signing-enabled false --out "$out" aligned.apk
apksigner verify --verbose "$out"
zipalign -c -P 16 4 "$out"
aapt dump badging "$out" | grep -E '^package:|^application-label:|^sdkVersion:'
sha256sum "$out"
