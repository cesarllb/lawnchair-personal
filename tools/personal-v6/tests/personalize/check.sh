#!/usr/bin/env bash
# Exercise the production cache without Android, Compose, or a live launcher.
set -euo pipefail
if [[ -n ${JAVA_HOME:-} ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
cd "$(dirname "$0")"
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
mkdir -p "$work"/{android/graphics,android/util,kotlin}
cat > "$work"/android/graphics/Bitmap.java <<'JAVA'
package android.graphics;
public class Bitmap {
    public boolean recycled;
    public boolean isRecycled() { return recycled; }
}
JAVA
cat > "$work"/android/util/Log.java <<'JAVA'
package android.util;
public class Log {
    public static int w(String tag, String message, Throwable error) { return 0; }
}
JAVA
cat > "$work"/kotlin/Pair.java <<'JAVA'
package kotlin;
public class Pair<A,B> {
    private final A a;
    private final B b;
    public Pair(A a, B b) { this.a = a; this.b = b; }
    public A getFirst() { return a; }
    public B getSecond() { return b; }
}
JAVA
javac --release 8 -Xlint:-options -sourcepath "$work" -d "$work/classes" \
    ../../personalize/java/app/lawnchair/personal/WallpaperThumbnails.java WallpaperScene.java
java -ea -cp "$work/classes" app.lawnchair.ui.popup.WallpaperScene
