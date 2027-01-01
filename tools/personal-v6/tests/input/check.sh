#!/usr/bin/env bash
# Use the actual field and loader, with a manually drained Android main queue.
set -euo pipefail
if [[ -n ${JAVA_HOME:-} ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
cd "$(dirname "$0")"
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT

stub() {
    local name=$1 file="$work/src/${1//.//}.java"
    mkdir -p "${file%/*}"
    printf 'package %s;\n' "${name%.*}" > "$file"
    cat >> "$file"
}
stub android.content.Context <<'JAVA'
public class Context {
    public final SharedPreferences prefs = new SharedPreferences();
    public Context getApplicationContext() { return this; }
    public SharedPreferences getSharedPreferences(String name, int mode) {
        assert name.equals("home_effects_v5");
        return prefs;
    }
}
JAVA
stub android.content.SharedPreferences <<'JAVA'
public class SharedPreferences {
    public int drawer;
    public Boolean enabled;
    public int getInt(String key,int fallback) { assert key.equals("drawer"); return drawer; }
    public boolean getBoolean(String key,boolean fallback) {
        assert key.equals("drawer_3d");
        return enabled != null ? enabled : fallback;
    }
}
JAVA
stub android.os.Build <<'JAVA'
public class Build { public static class VERSION { public static int SDK_INT = 34; } }
JAVA
stub android.os.SystemClock <<'JAVA'
public class SystemClock {
    public static long now = 10_000;
    public static long uptimeMillis() { return now; }
}
JAVA
stub android.os.Looper <<'JAVA'
public class Looper { public static Looper getMainLooper() { return new Looper(); } }
JAVA
stub android.os.Handler <<'JAVA'
import java.util.concurrent.*;
public class Handler {
    public static final BlockingQueue<Runnable> queue = new LinkedBlockingQueue<>();
    public Handler(Looper looper) {}
    public boolean post(Runnable r) { return queue.add(r); }
    public static Runnable next() throws InterruptedException {
        Runnable event = queue.poll(3, TimeUnit.SECONDS);
        if (event == null) throw new AssertionError("No publication scheduled");
        return event;
    }
}
JAVA
stub android.app.WallpaperManager <<'JAVA'
public class WallpaperManager {
    public static int FLAG_SYSTEM = 1, id, reads;
    public static WallpaperColors colors;
    private static final WallpaperManager manager = new WallpaperManager();
    public static WallpaperManager getInstance(android.content.Context context) { return manager; }
    public int getWallpaperId(int which) { assert which == FLAG_SYSTEM; return id; }
    public WallpaperColors getWallpaperColors(int which) {
        assert android.os.Build.VERSION.SDK_INT >= 27 && which == FLAG_SYSTEM;
        reads++;
        return colors;
    }
}
JAVA
stub android.app.WallpaperColors <<'JAVA'
import android.graphics.Color;
public class WallpaperColors {
    public Color getPrimaryColor() { return new Color(0xff127833); }
    public Color getSecondaryColor() { return new Color(0xff61d5c0); }
    public Color getTertiaryColor() { return new Color(0xff080321); }
}
JAVA
stub android.graphics.Color <<'JAVA'
public class Color {
    final int color;
    public Color(int color) { this.color = color; }
    public int toArgb() { return color; }
}
JAVA
stub android.graphics.Bitmap <<'JAVA'
public class Bitmap {
    private final int color;
    public boolean hardware;
    public Bitmap(int color) { this.color = color; }
    public boolean isRecycled() { return false; }
    public int getWidth() { return 1024; }
    public int getHeight() { return 2048; }
    public static Bitmap createScaledBitmap(Bitmap b,int w,int h,boolean filtered) {
        assert w == 96 && h == 192;
        return b;
    }
    public void getPixels(int[] rgb,int offset,int stride,int x,int y,int w,int h) {
        if (hardware) throw new IllegalStateException("Hardware only");
        assert w == 96 && h == 192 && rgb.length == w*h;
        java.util.Arrays.fill(rgb, color);
    }
}
JAVA
stub app.lawnchair.ui.preferences.visual.SurfaceEffects <<'JAVA'
import android.graphics.Bitmap;
public class SurfaceEffects {
    public static final SurfaceEffects INSTANCE = new SurfaceEffects();
    public static volatile Bitmap photo;
    public static volatile boolean denied;
    public static volatile int reads;
    public Bitmap readSource(android.content.Context app, int edge) {
        assert edge == 192;
        reads++;
        if (denied) throw new SecurityException();
        return photo;
    }
}
JAVA
stub app.lawnchair.studio.Art <<'JAVA'
public enum Art { OFF, SPLATS }
JAVA
stub app.lawnchair.studio.StudioStore <<'JAVA'
public class StudioStore {
    public static final StudioStore INSTANCE = new StudioStore();
    public StudioStore design(android.content.Context app) { return this; }
    public Art getArt() { return Art.OFF; }
}
JAVA
stub app.lawnchair.studio.StudioRuntime <<'JAVA'
public class StudioRuntime {
    public static final StudioRuntime INSTANCE = new StudioRuntime();
    public int changes;
    public void changed$lawnchair() { changes++; }
}
JAVA
stub app.lawnchair.personal.DrawerScene <<'JAVA'
public class DrawerScene {
    public static int changes;
    public static void refresh() { changes++; }
}
JAVA
javac --release 8 -Xlint:-options -sourcepath "$work/src" -d "$work/classes" \
    ../../splat/java/app/lawnchair/personal/{WallpaperField,WallpaperInput}.java CheckInput.java
java -ea -cp "$work/classes" app.lawnchair.personal.CheckInput
