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
        // The regular search widget has a 64dp box and up to 76dp of edge padding.
        // This bar paints exactly 48dp. Reserve the navigation area independently,
        // then 0..8dp up to 100%, with another 4.8dp per step above the default.
        float scale = Float.isFinite(factor) ? Math.max(0f, Math.min(1.7f, factor)) : 1f;
        margin = Math.round(touch * (Math.min(1f, scale) / 6f + Math.max(0f, scale - 1f)));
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
        int width = Math.min(Math.max(0, right - left), maxX - minX);
        int x = Math.max(minX, Math.min(left, maxX - width));

        int end = Math.max(0, host.getHeight() - bottom());
        int iconsEnd = Math.max(0, host.getHeight() - host.getPaddingBottom());
        int y = Math.min(end, Math.max(iconsEnd, end - height));
        int visible = end - y;
        if (bar.getMeasuredWidth() != width || bar.getMeasuredHeight() != visible) {
            bar.measure(makeMeasureSpec(width, EXACTLY), makeMeasureSpec(visible, EXACTLY));
        }
        bar.layout(x, y, x + width, end);
    }
}
