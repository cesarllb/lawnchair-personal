package app.lawnchair.personal;

import android.graphics.Rect;
import android.view.View;

import static android.view.View.MeasureSpec.EXACTLY;
import static android.view.View.MeasureSpec.makeMeasureSpec;

/** Geometry shared by the live dock and its preview, only for a stacked shortcuts bar. */
public final class QuickGeometry {
    public final int height;
    private final Rect insets;
    private final int margin;

    /** DeviceProfile owns this Rect and updates it in place when navigation changes. */
    public QuickGeometry(Rect insets, int touch, float factor) {
        this.insets = insets;
        height = touch;
        margin = margin(touch, factor);
    }

    static int margin(int touch, float factor) {
        // The regular search widget has a 64dp box and up to 76dp of edge padding.
        // The shortcut row reserves 48dp for touch. Reserve the navigation area independently,
        // then 0..8dp up to 100%, with another 4.8dp per step above the default.
        float scale = Float.isFinite(factor) ? Math.max(0f, Math.min(1.7f, factor)) : 1f;
        return Math.round(touch * (Math.min(1f, scale) / 6f + Math.max(0f, scale - 1f)));
    }

    // A whole number of targets must occupy a viewport at either scroll end.
    // Repeat the pixel remainder every page to avoid a clipped last glyph.
    static int slotWidth(int viewport, int touch, int index) {
        if (viewport < touch || touch <= 0) return Math.max(1, touch);
        int count = viewport / touch;
        return viewport / count + (index % count < viewport % count ? 1 : 0);
    }

    public int bottom() {
        return Math.max(0, insets.bottom) + margin;
    }

    public void layout(View bar, int left, int right) {
        View host = (View) bar.getParent();
        // Unequal cutouts or more dock columns than workspace columns can put
        // the centered native bounds outside the host. Resize the real child
        // (and its scroll viewport) rather than translating only the drawing.
        int minX = Math.min(host.getWidth(), Math.max(0, insets.left));
        int maxX = Math.max(minX, host.getWidth() - Math.max(0, insets.right));
        // The icon pager can extend to the edges of the display. Keep space
        // for the enclosing dock and preserve a minimum four-target viewport
        // on narrow devices. The view, scroll position and hit area move together.
        int edge = Math.min(Math.round(height * (20f / 48)), Math.max(0, (maxX - minX - 4 * height) / 2));
        minX += edge;
        maxX -= edge;
        int width = Math.min(Math.max(0, right - left), maxX - minX);
        int x = Math.max(minX, Math.min(left, maxX - width));

        int end = Math.max(0, host.getHeight() - bottom());
        int iconsEnd = Math.max(0, host.getHeight() - host.getPaddingBottom());
        int y = Math.min(end, Math.max(iconsEnd, end - height));
        int visible = end - y;
        boolean resized = bar instanceof QuickBar && ((QuickBar) bar).stacked(width, height);
        if (resized || bar.getMeasuredWidth() != width || bar.getMeasuredHeight() != visible) {
            bar.measure(makeMeasureSpec(width, EXACTLY), makeMeasureSpec(visible, EXACTLY));
        }
        bar.layout(x, y, x + width, end);
    }
}
