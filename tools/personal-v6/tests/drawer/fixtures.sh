#!/usr/bin/env bash
set -euo pipefail
root=${1:?missing temporary source directory}

test_double() {
    local name=$1 file="$root/${1//.//}.java"
    mkdir -p "${file%/*}"
    printf 'package %s;\n' "${name%.*}" > "$file"
    cat >> "$file"
}

test_double android.content.SharedPreferences <<'JAVA'
public class SharedPreferences {
    public final java.util.Map<String, Object> values = new java.util.HashMap<>();
    public int getInt(String key, int fallback) { return (Integer) values.getOrDefault(key, fallback); }
    public boolean getBoolean(String key, boolean fallback) { return (Boolean) values.getOrDefault(key, fallback); }
}
JAVA

test_double android.content.Context <<'JAVA'
import android.os.PowerManager;
public class Context {
    public final SharedPreferences prefs = new SharedPreferences();
    public final PowerManager power = new PowerManager();
    public SharedPreferences getSharedPreferences(String name, int mode) {
        if (!"home_effects_v5".equals(name)) throw new AssertionError(name);
        return prefs;
    }
    public Context getApplicationContext() { return this; }
    public <T> T getSystemService(Class<T> service) {
        if (service != PowerManager.class) throw new AssertionError(service);
        return service.cast(power);
    }
}
JAVA

test_double android.os.PowerManager <<'JAVA'
public class PowerManager {
    public boolean saving;
    public boolean isPowerSaveMode() { return saving; }
}
JAVA

test_double android.os.SystemClock <<'JAVA'
public class SystemClock {
    public static long now = 10_000;
    public static long uptimeMillis() { return now; }
}
JAVA

test_double android.animation.ValueAnimator <<'JAVA'
public class ValueAnimator {
    public static boolean animations = true;
    public static boolean areAnimatorsEnabled() { return animations; }
}
JAVA

test_double android.view.View <<'JAVA'
import android.content.Context;
public class View {
    private final Context context;
    public static final int VISIBLE = 0;
    public int getWindowVisibility() { return VISIBLE; }
    public int invalidations;
    private boolean focused = true, attached = true;
    private final java.util.List<Runnable> frames = new java.util.ArrayList<>();
    private final ViewTreeObserver observer = new ViewTreeObserver();
    public interface OnAttachStateChangeListener {
        void onViewAttachedToWindow(View v);
        void onViewDetachedFromWindow(View v);
    }
    private final java.util.Set<OnAttachStateChangeListener> listeners = new java.util.HashSet<>();
    public void addOnAttachStateChangeListener(OnAttachStateChangeListener l) { listeners.add(l); }
    public void removeOnAttachStateChangeListener(OnAttachStateChangeListener l) { listeners.remove(l); }
    public boolean isAttachedToWindow() { return attached; }
    public ViewTreeObserver getViewTreeObserver() { return observer; }
    public void focus(boolean on) { focused = on; observer.focus(on); }
    public void detach() {
        attached = false;
        for (OnAttachStateChangeListener l : new java.util.ArrayList<>(listeners)) l.onViewDetachedFromWindow(this);
    }
    public void postOnAnimation(Runnable callback) { frames.add(callback); }
    public void postOnAnimationDelayed(Runnable callback, long ms) { frames.add(callback); }
    public boolean removeCallbacks(Runnable callback) { return frames.remove(callback); }
    public void invalidate() { invalidations++; }
    public int pending() { return frames.size(); }
    public void tick() {
        android.os.SystemClock.now += 48;
        java.util.List<Runnable> previous = new java.util.ArrayList<>(frames);
        frames.clear();
        for (Runnable callback : previous) callback.run();
    }
    public View(Context context) { this.context = context; }
    public Context getContext() { return context; }
    public int getWidth() { return 1080; }
    public int getHeight() { return 2400; }
    public boolean isShown() { return true; }
    public boolean hasWindowFocus() { return focused; }
}
JAVA

test_double android.graphics.Path <<'JAVA'
public class Path {}
JAVA

test_double android.graphics.Bitmap <<'JAVA'
public class Bitmap {
    public enum Config { ARGB_8888 }
    private final int width, height;
    private Bitmap(int w, int h) { width = w; height = h; }
    public static Bitmap createBitmap(int w, int h, Config config) { return new Bitmap(w, h); }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
}
JAVA

test_double android.graphics.Canvas <<'JAVA'
public class Canvas {
    private final java.util.List<Path> stack = new java.util.ArrayList<>();
    public final Bitmap bitmap;
    public Path clip, tintClip;
    public int tint, tintCount, layerAlpha = 255;
    public Canvas() { this(null); }
    public Canvas(Bitmap target) { bitmap = target; }
    public int saveLayerAlpha(float l, float t, float r, float b, int alpha) {
        assert alpha >= 0 && alpha <= 255;
        layerAlpha = alpha;
        return save();
    }
    public int save() { stack.add(clip); return stack.size(); }
    public void restoreToCount(int count) {
        if (count < 1 || count > stack.size()) throw new AssertionError("Invalid canvas restore");
        while (stack.size() >= count) clip = stack.remove(stack.size() - 1);
    }
    public boolean clipPath(Path path) { clip = path; return true; }
    public void drawColor(int argb) { tint = argb; tintClip = clip; tintCount++; }
    public boolean restored() { return stack.isEmpty() && clip == null; }
}
JAVA

test_double android.view.ViewTreeObserver <<'JAVA'
public class ViewTreeObserver {
    public interface OnWindowFocusChangeListener { void onWindowFocusChanged(boolean focused); }
    private final java.util.Set<OnWindowFocusChangeListener> listeners = new java.util.HashSet<>();
    public boolean isAlive() { return true; }
    public void addOnWindowFocusChangeListener(OnWindowFocusChangeListener l) { listeners.add(l); }
    public void removeOnWindowFocusChangeListener(OnWindowFocusChangeListener l) { listeners.remove(l); }
    void focus(boolean focused) {
        for (OnWindowFocusChangeListener l : new java.util.ArrayList<>(listeners)) l.onWindowFocusChanged(focused);
    }
}
JAVA

test_double app.lawnchair.ui.preferences.visual.SurfaceEffects <<'JAVA'
import android.graphics.Canvas;
import android.graphics.Path;
import android.view.View;
public class SurfaceEffects {
    public static int draws;
    public static void backdrop(View host, Canvas canvas, String area, Path path) {
        assert host != null && "drawer".equals(area) && path == null;
        assert !app.lawnchair.personal.DrawerScene.enabled(host);
        draws++;
    }
}
JAVA

test_double app.lawnchair.personal.SplatRenderer <<'JAVA'
import android.content.Context;
import android.graphics.Canvas;
public class SplatRenderer {
    static int draws;
    static Canvas output;
    static android.graphics.Path drawnClip;
    static boolean animated, preview;
    static float amount, normalizedDepth;
    public static void drawer(Canvas canvas, Context context, int w, int h,
            float seconds, float depth, float progress, boolean animate, boolean sample) {
        if (w <= 0 || h <= 0 || !Float.isFinite(seconds) || !Float.isFinite(depth)
                || !(progress >= 0 && progress <= 1)) throw new AssertionError("Invalid scene parameters");
        output = canvas;
        assert output.tintCount == 0 : "Tint applied before sky";
        amount = progress;
        normalizedDepth = depth;
        drawnClip = canvas.clip;
        animated = animate;
        preview = sample;
        draws++;
    }
    public static void resetDrawer() {}
}
JAVA

test_double app.lawnchair.personal.Tilt <<'JAVA'
public class Tilt {
    static boolean open;
    public static void drawer(android.content.Context context, boolean on) { open = on; }
    public static boolean isMoving() { return false; }
}
JAVA
