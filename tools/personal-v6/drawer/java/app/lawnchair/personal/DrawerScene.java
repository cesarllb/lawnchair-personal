package app.lawnchair.personal;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewTreeObserver;
import app.lawnchair.ui.preferences.visual.SurfaceEffects;
import java.lang.ref.WeakReference;

/** All Apps draws its backdrop after the panel and before the grid and header. */
public final class DrawerScene implements Runnable, View.OnAttachStateChangeListener,
        ViewTreeObserver.OnWindowFocusChangeListener {
    private static final DrawerScene loop = new DrawerScene();
    private static WeakReference<View> target = new WeakReference<>(null);
    private static boolean loaded, enabled, zeroTintBlur, running, pending;
    private static PowerManager power;
    private static int tint;
    private static float depth, elapsed;
    // A restored, already-open All Apps view can be drawn before its first transition.
    private static float progress = 1f;
    private static long lastDraw;
    private static Bitmap thumbnail;
    private static int thumbnailRadius;

    private DrawerScene() {}

    /** Only this mode bypasses SurfaceEffects.photo and the desktop's blur layer. */
    public static boolean enabled(View view) {
        if (view == null) return false;
        if (!loaded) {
            Context context = view.getContext().getApplicationContext();
            SharedPreferences prefs = context.getSharedPreferences("home_effects_v5", 0);
            boolean gaussian = prefs.getInt("drawer", 0) == 2;
            enabled = gaussian && prefs.getBoolean("drawer_3d", false);
            zeroTintBlur = gaussian && !enabled && prefs.getInt("drawer_tint", 60) == 0;
            if (enabled) {
                depth = normalize(prefs.getInt("drawer_radius", 20));
                tint = (Math.min(100, Math.max(0, prefs.getInt("drawer_tint", 60))) * 255 + 50) / 100;
                power = context.getSystemService(PowerManager.class);
            }
            loaded = true;
        }
        return enabled;
    }

    private static float normalize(int radius) {
        return Math.max(1, Math.min(50, radius)) / 50f;
    }

    public static void refresh() {
        View view = target.get();
        unbind();
        loaded = enabled = zeroTintBlur = false;
        thumbnail = null;
        SplatRenderer.resetDrawer();
        if (view != null) view.invalidate();
    }

    public static void transition(Context context, float amount) {
        progress = Math.max(0f, Math.min(1f, amount));
        if (progress == 0f) {
            if (running || target.get() != null) unbind();
            elapsed = 0;
        }
    }

    public static Bitmap preview(Context context, int radius) {
        if (thumbnail == null || thumbnailRadius != radius) {
            // Compose retains the previous image until its next frame.
            Bitmap image = Bitmap.createBitmap(384, 192, Bitmap.Config.ARGB_8888);
            SplatRenderer.drawer(new Canvas(image), context, 384, 192, 0f,
                    normalize(radius), 1f, false, true);
            thumbnail = image;
            thumbnailRadius = radius;
        }
        return thumbnail;
    }

    public static void draw(View scrim, Canvas canvas, Path sheet, int color) {
        if (progress <= 0f || scrim == null) return;
        if (!enabled(scrim)) {
            // ScrimView skips its backdrop when the color is transparent. Only
            // fill that gap for a zero-tint fullscreen drawer. Sheets already
            // draw the blur inside their own path, even at zero opacity.
            if (zeroTintBlur && sheet == null && (color >>> 24) == 0) {
                int save = progress < 1f ? canvas.saveLayerAlpha(0, 0, scrim.getWidth(),
                        scrim.getHeight(), Math.round(255 * progress)) : -1;
                try {
                    SurfaceEffects.backdrop(scrim, canvas, "drawer", null);
                } finally {
                    if (save >= 0) canvas.restoreToCount(save);
                }
            }
            return;
        }
        int w = scrim.getWidth(), h = scrim.getHeight();
        if (w <= 0 || h <= 0) return;
        if (tint == 255) {
            // The existing panel already covers the scene at 100% tint.
            if (target.get() != null) unbind();
            return;
        }
        if (target.get() != scrim) {
            unbind();
            target = new WeakReference<>(scrim);
            scrim.addOnAttachStateChangeListener(loop);
            scrim.getViewTreeObserver().addOnWindowFocusChangeListener(loop);
        }

        boolean animate = visible(scrim) && (power == null || !power.isPowerSaveMode())
                && ValueAnimator.areAnimatorsEnabled();
        long now = SystemClock.uptimeMillis();
        if (animate) {
            if (!running) {
                Tilt.drawer(scrim.getContext(), true);
                running = true;
            } else {
                elapsed += Math.min(80L, now - lastDraw) * .001f;
            }
            lastDraw = now;
        } else {
            pause();
        }

        int saved = canvas.save();
        try {
            if (sheet != null) canvas.clipPath(sheet);
            // In full screen the old workspace fades out with the vertical swipe.
            // The rounded sheet already has its own animated outline.
            if (sheet == null && progress < 1f) {
                canvas.saveLayerAlpha(0, 0, w, h, Math.round(255f * progress));
            }
            SplatRenderer.drawer(canvas, scrim.getContext(), w, h, elapsed, depth, progress, animate, false);
            // Use the configured tint exactly once over the opaque sky. A fully opaque
            // theme panel underneath must not silently override the user's slider.
            if (tint != 0) canvas.drawColor((color & 0x00ffffff) | (tint << 24));
        } finally {
            canvas.restoreToCount(saved);
        }
        if (animate && !pending) schedule(scrim);
    }

    private static boolean visible(View v) {
        return v.isAttachedToWindow() && v.isShown() && v.hasWindowFocus()
                && v.getWindowVisibility() == View.VISIBLE;
    }

    private static void schedule(View scrim) {
        pending = true;
        // The apps container invalidates the scrim on each translation.
        // Keep just a slow fallback while the finger rests on the sheet.
        if (progress >= 1f && Tilt.isMoving()) scrim.postOnAnimation(loop);
        else scrim.postOnAnimationDelayed(loop, 32);
    }

    @Override public void run() {
        pending = false;
        View scrim = target.get();
        // Stop even if an occluding view prevents the next draw or the transition
        // controller is removed without sending its final progress callback.
        if (scrim == null || !visible(scrim) || SystemClock.uptimeMillis() - lastDraw > 400) {
            pause();
            return;
        }
        scrim.invalidate();
        if (running) schedule(scrim);
    }

    private static void pause() {
        View v = target.get();
        if (pending && v != null) v.removeCallbacks(loop);
        pending = false;
        if (running) Tilt.drawer(null, false);
        running = false;
    }

    private static void unbind() {
        pause();
        View v = target.get();
        if (v != null) {
            v.removeOnAttachStateChangeListener(loop);
            ViewTreeObserver observer = v.getViewTreeObserver();
            if (observer.isAlive()) observer.removeOnWindowFocusChangeListener(loop);
        }
        target.clear();
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        View v = target.get();
        if (!focus) pause();
        else if (v != null) v.invalidate();
    }

    @Override public void onViewAttachedToWindow(View v) {}
    @Override public void onViewDetachedFromWindow(View v) {
        if (v == target.get()) unbind();
    }
}
