package app.lawnchair.personal;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import com.android.launcher3.icons.DotRenderer;

/** Styling and cached notification state for one expanded folder preview. */
public final class LargeFolderPanel {
    private final boolean defaultColor;
    private final float density;
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final DotRenderer.DrawParams dot = new DotRenderer.DrawParams();
    private final int[] totals;
    private RectF cells;
    private DotRenderer renderer;
    private int iconSize, recorded;
    public float scale;

    public LargeFolderPanel(int count, float density, boolean defaultColor) {
        this.defaultColor = defaultColor;
        this.density = density;
        totals = new int[count + 1];
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1f, .65f * density));
        // DotRenderer gives Lawnchair's custom badge and text colors priority.
        dot.dotColor = 0xffed572d;
    }

    public float layout(RectF plate, RectF content) {
        float shortSide = Math.min(plate.width(), plate.height());
        if (shortSide <= 0) return 0;
        float indicator = plate.bottom - content.bottom;
        // Keep a balanced panel on narrow/tall grids. Leave the label and
        // native pager indicator outside the 3x3 touch area.
        float limit = shortSide * 1.18f;
        plate.inset(Math.max(0, plate.width() - limit) / 2,
                Math.max(0, plate.height() - limit) / 2);
        float padding = Math.min(9 * density, shortSide * .052f);
        content.set(plate);
        content.bottom -= indicator;
        content.inset(padding, padding);
        cells = content;
        return shortSide * .215f;
    }

    public int color(int original) {
        // Keep explicit colors and opacity (including zero) from the native
        // preview. Only the opaque default surface gains a translucent tint.
        return defaultColor && (original >>> 24) == 255
                ? (original & 0x00ffffff) | 0x72000000 : original;
    }

    public void rim(Canvas canvas, RectF plate, float radius, int color) {
        int alpha = color >>> 24;
        if (alpha == 0) return;
        rim.setColor((Math.round(.22f * alpha) << 24) | 0x00ffffff);
        canvas.drawRoundRect(plate, radius, radius, rim);
    }

    public void reset(DotRenderer renderer, int iconSize) {
        this.renderer = renderer;
        this.iconSize = iconSize;
        recorded = 0;
    }

    /** Called from the existing notification pass, once per folder item.
     * Prefix sums let the overflow tile show its total without walking the folder on draw. */
    public void record(int count) {
        if (recorded + 1 >= totals.length) return;
        totals[recorded + 1] = totals[recorded] + Math.max(0, count);
        recorded++;
    }

    public void badges(Canvas canvas, LargeFolderGrid grid, int start, float shift, boolean rtl) {
        if (scale <= 0 || cells == null || renderer == null || iconSize <= 0
                || totals[recorded] == 0 || start >= recorded) return;
        float size = grid.iconSize(cells.width(), cells.height());
        int side = Math.round(size);
        if (side < 1) return;
        dot.scale = scale * size / iconSize;
        dot.leftAlign = rtl;
        for (int i = 0; i < grid.slotCount() && start + i < recorded; i++) {
            int end = i == 8 ? recorded : start + i + 1;
            int count = totals[end] - totals[start + i];
            if (count <= 0) continue;
            int l = Math.round(cells.left + shift + grid.centerX(i, rtl) * cells.width() - side * .5f);
            int t = Math.round(cells.top + grid.centerY(i) * cells.height() - side * .5f);
            dot.iconBounds.set(l, t, l + side, t + side);
            renderer.draw(canvas, dot, count);
        }
    }
}
