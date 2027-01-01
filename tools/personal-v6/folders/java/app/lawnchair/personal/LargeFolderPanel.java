package app.lawnchair.personal;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import com.android.launcher3.folder.FolderIcon;
import static app.lawnchair.personal.FolderPattern.*;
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
    private int kind = ONE_UI, w = 2, h = 2;
    private Path outline;
    private final FolderTriangle triangle = new FolderTriangle();
    private final Paint spot = new Paint(Paint.ANTI_ALIAS_FLAG);

    public void configure(FolderIcon icon) {
        kind = FolderLook.format(icon.mInfo);
        w = icon.mInfo.spanX;
        h = icon.mInfo.spanY;
    }

    public LargeFolderGrid page(int index) {
        return new LargeFolderGrid(kind, w, h, totals.length - 1, index);
    }

    public void clip(Path path, RectF plate, float radius) {
        outline = path;
        if (kind == TRIANGLE) triangle.path(path, plate.centerX(), plate.centerY(), plate.width());
        else path.addRoundRect(plate, radius, radius, Path.Direction.CW);
    }

    public void draw(Canvas canvas, RectF plate, float radius, Paint fill) {
        if (kind == TRIANGLE) canvas.drawPath(outline, fill);
        else canvas.drawRoundRect(plate, radius, radius, fill);
        rim(canvas, plate, radius, fill.getColor());
        if (trio(kind)) hub(canvas, cells, kind, spot);
    }

    static void hub(Canvas canvas, RectF bounds, int type, Paint paint) {
        float x = bounds.centerX(), y = bounds.top + bounds.height() * LargeFolderGrid.hubY(type);
        float radius = Math.min(bounds.width(), bounds.height()) * .077f;
        paint.setColor(0x660b101e);
        canvas.drawCircle(x, y, radius, paint);
        paint.setColor(0x65ffffff);
        canvas.drawCircle(x, y, radius * .78f, paint);
        paint.setColor(0xfaffffff);
        canvas.drawCircle(x, y, radius * .39f, paint);
    }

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
        if (trio(kind) || kind == ONE_UI) {
            float limit = trio(kind) ? shortSide : shortSide * 1.18f;
            plate.inset(Math.max(0, plate.width() - limit) / 2,
                    Math.max(0, plate.height() - limit) / 2);
        }
        float padding = Math.min(9 * density, shortSide * .052f);
        content.set(plate);
        content.bottom -= indicator;
        // Preserve the triangle's side tangents when making room for dots.
        if (trio(kind)) {
            content.inset(indicator / 2, 0);
            padding *= .48f;
        }
        content.inset(padding, padding);
        cells = content;
        return shortSide * (kind == CAPSULE || kind == CIRCLE ? .5f : .215f);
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
        if (kind == TRIANGLE) canvas.drawPath(outline, rim);
        else canvas.drawRoundRect(plate, radius, radius, rim);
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
        grid.iconSize(cells.width(), cells.height());
        dot.leftAlign = rtl;
        for (int i = 0; i < grid.slotCount() && start + i < recorded; i++) {
            int end = i == grid.visibleCount() ? recorded : start + i + 1;
            int count = totals[end] - totals[start + i];
            if (count <= 0) continue;
            float size = grid.sizeAt(i);
            int side = Math.round(size);
            if (side < 1) continue;
            dot.scale = scale * Math.min(size / iconSize, 1.25f);
            int l = Math.round(cells.left + shift + grid.centerX(i, rtl) * cells.width() - side * .5f);
            int t = Math.round(cells.top + grid.centerY(i) * cells.height() - side * .5f);
            // The outermost notification must also fit inside the capsule's
            // rounded end. Move its anchor inward without shrinking the count.
            int inset = kind == CAPSULE ? Math.round(side * .16f) : 0;
            dot.iconBounds.set(l + inset, t + inset, l + side - inset, t + side - inset);
            renderer.draw(canvas, dot, count);
        }
    }
}
