package app.lawnchair.personal;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import app.lawnchair.ui.preferences.visual.SurfaceEffects;

/** One background for both the launcher and the native Hotseat preview.
 * No padding or outline clip is applied to the view or its children. */
public final class DockBackdrop extends Drawable implements
        SharedPreferences.OnSharedPreferenceChangeListener, View.OnLayoutChangeListener {
    private final View host, icons, search;
    private final SharedPreferences prefs;
    private final Path shape = new Path();
    private final DockShape box = new DockShape();
    private final Rect safe = new Rect();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] corners = new float[8];
    private int mode, tint, rgb, left, top, right, bottom;
    private int alpha = 255;
    private float cornerDp;
    private boolean floating, showSearch, dirty = true;

    private DockBackdrop(View host, View icons, View search) {
        this.host = host;
        this.icons = icons;
        this.search = search;
        prefs = host.getContext().getSharedPreferences("home_effects_v5", 0);
        // SharedPreferences holds listeners weakly. Keep this active for both
        // attached views and the offscreen preview, which can be detached.
        prefs.registerOnSharedPreferenceChangeListener(this);
        icons.addOnLayoutChangeListener(this);
        search.addOnLayoutChangeListener(this);
    }

    public static void install(View host, View icons, View search, int rgb, int left,
                               int top, int right, int bottom, float cornerDp) {
        Drawable old = host.getBackground();
        DockBackdrop bg = old instanceof DockBackdrop
                ? (DockBackdrop) old : new DockBackdrop(host, icons, search);
        if (bg.cornerDp != cornerDp || bg.left != left || bg.top != top
                || bg.right != right || bg.bottom != bottom) bg.dirty = true;
        bg.rgb = rgb & 0x00ffffff;
        bg.cornerDp = cornerDp;
        bg.left = left;
        bg.top = top;
        bg.right = right;
        bg.bottom = bottom;
        bg.read();
        if (old != bg) host.setBackground(bg);
        bg.invalidateSelf();
    }

    public static void insets(View host, Rect system) {
        Drawable current = host.getBackground();
        if (!(current instanceof DockBackdrop)) return;
        DockBackdrop bg = (DockBackdrop) current;
        // Ignore the status bar for a bottom dock, or the opposite edge for
        // a side dock. Only reserve bars that actually overlap the hotseat.
        int gravity = ((FrameLayout.LayoutParams) host.getLayoutParams()).gravity;
        int l = gravity == Gravity.RIGHT ? 0 : system.left;
        int r = gravity == Gravity.LEFT ? 0 : system.right;
        int t = gravity == Gravity.BOTTOM ? 0 : system.top;
        if (bg.safe.left != l || bg.safe.top != t || bg.safe.right != r
                || bg.safe.bottom != system.bottom) {
            bg.safe.set(l, t, r, system.bottom);
            bg.dirty = true;
            bg.invalidateSelf();
        }
    }

    private void read() {
        mode = prefs.getInt("dock", 0);
        tint = (Math.max(0, Math.min(100, prefs.getInt("dock_tint", 60))) * 255 + 50) / 100;
        paint.setColor(rgb | (tint << 24));
        boolean next = prefs.getBoolean("dock_floating", false);
        if (next != floating) dirty = true;
        floating = next;
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        if (key == null || key.equals("dock") || key.startsWith("dock_")) {
            read();
            invalidateSelf();
        }
    }

    @Override protected void onBoundsChange(Rect bounds) {
        dirty = true;
    }

    @Override public void onLayoutChange(View v, int l, int t, int r, int b,
                                         int oldL, int oldT, int oldR, int oldB) {
        if (l != oldL || t != oldT || r != oldR || b != oldB) {
            dirty = true;
            invalidateSelf();
        }
    }

    private boolean hasSearch() {
        // v6 inflates a zero-height plain View when the bar is disabled.
        // Hotseat.onMeasure can still give that placeholder a nonzero size.
        ViewGroup.LayoutParams lp = search.getLayoutParams();
        return search.getVisibility() == View.VISIBLE && search.getClass() != View.class
                && (lp == null || lp.height != 0) && search.getWidth() > 0 && search.getHeight() > 0;
    }

    private void rebuild(Rect bounds, boolean includeSearch) {
        int w = bounds.width(), h = bounds.height();
        int l = icons.getLeft(), t = icons.getTop(), r = icons.getRight(), b = icons.getBottom();
        float density = host.getResources().getDisplayMetrics().density;
        // A pill above the icons has its own silhouette and wallpaper effect.
        // End the search row before starting either kind of dock background.
        int origin = 0;
        if (includeSearch && search instanceof SearchPill && search.getBottom() <= t
                && t < h && b > t) {
            origin = Math.max(search.getBottom(), t - Math.round(10 * density));
            t -= origin;
            b -= origin;
            h -= origin;
        } else if (includeSearch) {
            l = Math.min(l, search.getLeft());
            t = Math.min(t, search.getTop());
            r = Math.max(r, search.getRight());
            b = Math.max(b, search.getBottom());
        }
        box.update(w, h, density, floating, cornerDp, l, t, r, b,
                safe.left, safe.top, safe.right, safe.bottom, left, top, right, bottom);
        if (includeSearch && search instanceof QuickBar && ((QuickBar) search).isStacked()
                && search.getTop() >= icons.getBottom() && icons.getHeight() > 0) {
            box.fitShortcuts(density, safe.left, w - safe.right, h - safe.bottom,
                    search.getLeft(), search.getTop(), search.getRight(), search.getBottom());
        }
        corners[0] = corners[1] = corners[2] = corners[3] = box.topRadius;
        corners[4] = corners[5] = corners[6] = corners[7] = box.bottomRadius;
        shape.rewind();
        shape.addRoundRect(bounds.left + box.left, bounds.top + origin + box.top,
                bounds.left + box.right, bounds.top + origin + box.bottom, corners, Path.Direction.CW);
        showSearch = includeSearch;
        dirty = false;
    }

    @Override public void draw(Canvas canvas) {
        if ((mode != 1 && mode != 2) || alpha == 0 || (mode == 1 && tint == 0)) return;
        Rect bounds = getBounds();
        if (bounds.isEmpty()) return;
        boolean includeSearch = hasSearch();
        if (dirty || includeSearch != showSearch) rebuild(bounds, includeSearch);
        // The optional Drawable alpha affects the whole backdrop. The editor
        // controls just the tint, so 0% tint still allows a clear Gaussian blur.
        int save = alpha < 255 ? canvas.saveLayerAlpha(bounds.left, bounds.top,
                bounds.right, bounds.bottom, alpha) : -1;
        try {
            if (mode == 2 && tint < 255) SurfaceEffects.backdrop(host, canvas, "dock", shape);
            if (tint != 0) canvas.drawPath(shape, paint);
        } finally {
            if (save >= 0) canvas.restoreToCount(save);
        }
    }

    @Override public void setAlpha(int value) {
        int next = Math.max(0, Math.min(255, value));
        if (next != alpha) {
            alpha = next;
            invalidateSelf();
        }
    }

    @Override public int getAlpha() { return alpha; }

    @Override public void setColorFilter(ColorFilter filter) {
        paint.setColorFilter(filter);
        invalidateSelf();
    }

    @Override public ColorFilter getColorFilter() { return paint.getColorFilter(); }

    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
