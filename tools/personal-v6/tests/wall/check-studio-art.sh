#!/usr/bin/env bash
# Usage: bash check-studio-art.sh emulator-5554 Personal.apk
# This test loads code from the supplied build. Use a test emulator, API 27+.
set -euo pipefail
[[ $# == 2 && "$1" =~ ^emulator-[0-9]+$ && -f "$2" ]] || exit 2
device=(adb -s "$1")
[[ $("${device[@]}" shell getprop ro.build.version.sdk) -ge 27 ]] || exit 2
tmp=$(mktemp -d)
remote=/data/local/tmp/studio-check-${tmp##*/}
jar="$ANDROID_HOME/platforms/android-37.2/android.jar"
trap 'rm -rf -- "$tmp"' EXIT
javac --release 8 -Xlint:-options -cp "$jar" -d "$tmp" "$(dirname "$0")/StudioVerification.java"
d8 --min-api 27 --lib "$jar" --output "$tmp/test.jar" "$tmp/StudioVerification.class"
unzip -q "$2" 'classes*.dex' -d "$tmp"
"${device[@]}" shell mkdir "$remote"
trap '"${device[@]}" shell rm -rf "$remote"; rm -rf -- "$tmp"' EXIT
"${device[@]}" push "$tmp/test.jar" "$tmp"/classes*.dex "$remote/"
"${device[@]}" shell "cd $remote && chmod 444 test.jar classes*.dex && CLASSPATH=$remote/test.jar app_process /system/bin StudioVerification classes*.dex"
