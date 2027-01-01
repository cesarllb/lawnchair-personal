package app.lawnchair.personal;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Layout silhouettes for both Studio's schematic markers and the editor's swatches. */
public final class FolderGlyph {
    private static final ThreadLocal<FolderGlyph[]> MARKERS = new ThreadLocal<FolderGlyph[]>() {
        @Override protected FolderGlyph[] initialValue() { return new FolderGlyph[16]; }
    };

    private final int shape, pattern;
    private final LargeFolderGrid grid;
    private final FolderTriangle triangle = new FolderTriangle();
    private final Path outline = new Path();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    FolderGlyph(int shape, int w, int h) {
        this.shape = shape;
        switch (shape) {
            case FolderArt.TRIANGLE: pattern = FolderPattern.TRIANGLE; break;
            case FolderArt.CIRCLE: pattern = FolderPattern.CIRCLE; break;
            case FolderArt.CAPSULE: pattern = FolderPattern.CAPSULE; break;
            case FolderArt.HERO: pattern = FolderPattern.HERO; break;
            default: throw new IllegalArgumentException("Unsupported layout");
        }
        grid = new LargeFolderGrid(pattern, w, h, 5, 0);
    }

    static boolean supports(int shape) {
        return shape >= FolderArt.HERO && shape <= FolderArt.CAPSULE;
    }

    public static boolean marker(Canvas canvas, RectF bounds, int shape) {
        if (!supports(shape)) return false;
        float w = bounds.width(), h = bounds.height();
        boolean tall = h > w * 1.3f;
        boolean longStrip = Math.max(w, h) > Math.min(w, h) * 2.55f;
        int index = (shape - FolderArt.HERO) * 4 + (tall ? 1 : 0);
        if (shape == FolderArt.CAPSULE && longStrip) index += 2;
        FolderGlyph[] cache = MARKERS.get();
        FolderGlyph glyph = cache[index];
        if (glyph == null) {
            int length = longStrip ? 3 : 2;
            glyph = cache[index] = new FolderGlyph(shape, tall ? 1 : length, tall ? length : 1);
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
        } else canvas.drawRoundRect(plate, radius, radius, paint);
        if (FolderPattern.trio(pattern)) LargeFolderPanel.hub(canvas, plate, pattern, paint);
        grid.iconSize(plate.width(), plate.height());
        for (int i = 0; i < grid.slotCount(); ++i) {
            float x = plate.left + plate.width() * grid.centerX(i, rtl);
            float y = plate.top + plate.height() * grid.centerY(i);
            float r = grid.sizeAt(i) * .43f;
            paint.setColor(i % 3 == 0 ? 0xffffd6ac : i % 3 == 1 ? 0xffbbceff : 0xffbff7ec);
            canvas.drawRoundRect(x-r, y-r, x+r, y+r, r*.7f, r*.7f, paint);
        }
    }
}
