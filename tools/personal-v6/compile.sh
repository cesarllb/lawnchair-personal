#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
work="$1"
jar="$ANDROID_HOME/platforms/android-37.2/android.jar"
mkdir -p "$work"/{stub,java,code}
python3 -B home/stack.py --stubs "$work/stub"
python3 ui/stubs.py "$work/stub"
python3 dock/stubs.py "$work/stub"
python3 -B folders/stubs.py "$work/stub"
python3 -B folders/large.py --stubs "$work/stub"
python3 -B wall/library_stubs.py "$work/stub"
javac --release 8 -Xlint:-options -cp "$jar" -d "$work/stub" $(find "$work/stub" -name '*.java')
javac --release 8 -Xlint:-options -cp "$jar:$work/stub" -d "$work/java" ../../lawnchair/src/app/lawnchair/personal/{PillSlot,SearchPill,DockSample,DockMetrics,GlanceLayout}.java $(find ui wall dock splat drawer folders home personalize -path '*/java/*.java')
d8 --release --min-api 26 --lib "$jar" --classpath "$work/stub" --output "$work/code" $(find "$work/java" -name '*.class')
