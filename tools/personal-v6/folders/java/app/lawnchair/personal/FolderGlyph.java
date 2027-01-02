package app.lawnchair.personal;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Layout silhouettes for both Studio's schematic markers and the editor's swatches. */
public final class FolderGlyph {
    private static final ThreadLocal<FolderGlyph[]> MARKERS = new ThreadLocal<FolderGlyph[]>() {
        @Override protected FolderGlyph[] initialValue() {
            return new FolderGlyph[4 * FolderPattern.CHOICES.length];
        }
    };
    private static final int[] COLORS = {0xffffd1a8, 0xffadceff, 0xffacf3d7, 0xffe2c3ff, 0xffffa8bc};
    private final int shape, pattern;
    private final LargeFolderGrid grid;
    private final FolderTriangle triangle = new FolderTriangle();
    private final Path outline = new Path();
    private final RectF cells = new RectF();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    FolderGlyph(int shape, int w, int h) {
        this.shape = shape;
        pattern = FolderPattern.CHOICES[indexOf(shape)];
        grid = new LargeFolderGrid(pattern, w, h, FolderPattern.capacity(pattern, w, h), 0);
    }

    // Artwork IDs skip the rounded-cover range. Never use a bit mask as a subscript.
    private static int indexOf(int shape) {
        for (int i = 0; i < FolderPattern.CHOICES.length; ++i) {
            int kind = FolderPattern.CHOICES[i];
            if (kind != FolderPattern.CLASSIC && FolderArt.expandedShape(kind) == shape) return i;
        }
        return -1;
    }

    static boolean supports(int shape) { return indexOf(shape) >= 0; }

    public static boolean marker(Canvas canvas, RectF bounds, int shape) {
        int layout = indexOf(shape);
        if (layout < 0) return false;
        float w = bounds.width(), h = bounds.height();
        boolean tall = h > w * 1.3f;
        boolean wide = w > h * 1.3f;
        boolean longStrip = Math.max(w, h) > Math.min(w, h) * 2.55f;
        // Four capsule orientations, or normal/square/tall for other shapes.
        int variant = shape == FolderArt.CAPSULE
                ? (tall ? 1 : 0) + (longStrip ? 2 : 0)
                : tall ? 1 : wide ? (longStrip ? 3 : 2) : 0;
        int index = layout * 4 + variant;
        FolderGlyph[] cache = MARKERS.get();
        FolderGlyph glyph = cache[index];
        if (glyph == null) {
            int length = longStrip ? 3 : 2;
            int columns = tall ? 1 : length;
            int rows = tall ? length : (wide || shape == FolderArt.CAPSULE ? 1 : 2);
            glyph = cache[index] = new FolderGlyph(shape, columns, rows);
        }
        glyph.draw(canvas, bounds, false);
        return true;
    }

    void draw(Canvas canvas, RectF plate, boolean rtl) {
        float side = Math.min(plate.width(), plate.height());
        float radius = side * FolderArt.rounding(shape);
        paint.setColor(0xff282539);
        if (shape == FolderArt.TRIANGLE) {
            triangle.path(outline, plate.centerX(), plate.centerY(), side);
            canvas.drawPath(outline, paint);
        } else if (FolderSilhouette.custom(pattern)) {
            outline.rewind();
            FolderSilhouette.path(outline, plate, pattern);
            canvas.drawPath(outline, paint);
        } else canvas.drawRoundRect(plate, radius, radius, paint);
        cells.set(plate);
        float padding = side * (FolderPattern.trio(pattern) ? .025f : .052f);
        cells.inset(padding, padding);
        if (FolderPattern.trio(pattern) || pattern == FolderPattern.RADIAL)
            LargeFolderPanel.hub(canvas, cells, pattern, paint);
        grid.iconSize(cells.width(), cells.height());
        for (int draw = 0; draw < grid.slotCount(); ++draw) {
            int i = grid.drawSlot(draw);
            float x = cells.left + cells.width() * grid.centerX(i, rtl);
            float y = cells.top + cells.height() * grid.centerY(i);
            float r = grid.sizeAt(i) * .45f;
            paint.setColor(COLORS[i % COLORS.length]);
            canvas.drawRoundRect(x-r, y-r, x+r, y+r, r*.74f, r*.74f, paint);
        }
    }
}
