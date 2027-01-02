package app.lawnchair.personal;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import app.lawnchair.studio.Decor;
import app.lawnchair.studio.Ornament;

/** A miniature folder, drawn with the same ornament as the live target. */
final class OrnamentSwatch extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF plate = new RectF();
    private final int shape;
    private int color;
    private final Decor decor;
    private final FolderGlyph glyph;

    OrnamentSwatch(int shape, int color, Ornament type, int width, int height, int size) {
        this.shape = shape;
        this.color = color;
        decor = new Decor(type, 0, 100, 40, false);
        setBounds(0, 0, size, size);
        glyph = FolderGlyph.supports(shape) ? new FolderGlyph(shape, width, height) : null;
        float side = size * (shape == FolderArt.WHEEL ? .98f : type == Ornament.NONE ? .88f : .69f);
        float ratio = shape == FolderArt.EXPANDED || shape == FolderArt.CAPSULE || shape == FolderArt.HERO
                || shape == FolderArt.ARC || shape == FolderArt.STACK
                ? Math.max(.42f, Math.min(2.38f, width / (float) height)) : 1;
        float dx = side * .5f * Math.min(1, ratio), dy = side * .5f / Math.max(1, ratio);
        float mid = size * .5f;
        plate.set(mid - dx, mid - dy, mid + dx, mid + dy);
    }

    void setPreviewColor(int value) {
        color = value;
        invalidateSelf();
    }

    @Override public void draw(Canvas canvas) {
        float side = Math.min(plate.width(), plate.height());
        float radius = side * FolderArt.rounding(shape);
        paint.setColor(0xff282539);
        if (glyph != null) glyph.draw(canvas, plate, getLayoutDirection() == 1);
        else canvas.drawRoundRect(plate, radius, radius, paint);
        FolderArt.draw(canvas, plate, shape, color, decor, 0, 0);
        if (glyph != null) return;
        int kind = shape & 15;
        int n = kind == FolderArt.ONE_UI ? 3 : kind == FolderArt.COVER || kind == FolderArt.DOCK_COVER ? 1 : 2;
        int count = kind == FolderArt.WHEEL ? 8 : n * n;
        float step = side * .59f / n;
        for (int i = 0; i < count; i++) {
            double angle = i * Math.PI / 4;
            float dx = kind == FolderArt.WHEEL ? side * .28f * (float) Math.cos(angle) : step * (i % n - (n - 1) * .5f);
            float dy = kind == FolderArt.WHEEL ? side * .28f * (float) Math.sin(angle) : step * (i / n - (n - 1) * .5f);
            float r = kind == FolderArt.WHEEL ? .052f * side : .32f * step;
            float x = plate.centerX() + dx, y = plate.centerY() + dy;
            paint.setColor(i % 3 == 0 ? 0xffffe8cf : i % 3 == 1 ? 0xffbbceff : 0xffbff7ec);
            canvas.drawRoundRect(x - r, y - r, x + r, y + r, r * .7f, r * .7f, paint);
        }
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
