#!/usr/bin/env bash
# Use only in a disposable emulator. No test code is linked into Personal.
set -eu
out=$(realpath -m "$1")
source_dir=$(dirname "$0")
jar="$ANDROID_HOME/platforms/android-37.2/android.jar"
mkdir -p "$out/classes"
cat > "$out/AndroidManifest.xml" <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="personal.backupcheck">
  <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35" />
  <application android:testOnly="true" />
  <instrumentation android:name=".BackupProbe" android:targetPackage="app.lawnchair.debu6" />
</manifest>
XML
javac --release 8 -Xlint:-options -cp "$jar" -d "$out/classes" "$source_dir/BackupProbe.java"
d8 --min-api 26 --lib "$jar" --output "$out" $(find "$out/classes" -name '*.class')
cd "$out"
aapt package -f -M AndroidManifest.xml -I "$jar" -F base.apk
aapt add base.apk classes.dex
zipalign -f 4 base.apk aligned.apk
apksigner sign --ks "${PERSONAL_KEYSTORE:?}" --ks-pass pass:android --out probe.apk aligned.apk
