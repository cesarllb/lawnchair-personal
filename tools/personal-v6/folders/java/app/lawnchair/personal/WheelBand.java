package app.lawnchair.personal;

import android.graphics.Canvas;
import android.graphics.Paint;

/** A frosted ring between the center button and the orbiting icons. */
final class WheelBand {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    WheelBand() {
        paint.setStyle(Paint.Style.STROKE);
    }

    void draw(Canvas canvas, float cx, float cy, float inner, float outer) {
        float gap = outer - inner;
        float width = Math.min(gap * .4f, inner * .52f);
        if (width < 2f) return;
        float radius = inner + gap * .43f;
        float rim = Math.max(1f, width * .075f);
        paint.setStrokeWidth(width);
        paint.setColor(0x36dfd4ff);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setStrokeWidth(rim);
        paint.setColor(0x8bfff9ff);
        canvas.drawCircle(cx, cy, radius - (width - rim) / 2, paint);
        paint.setColor(0x5cd5c4ff);
        canvas.drawCircle(cx, cy, radius + (width - rim) / 2, paint);
    }
}
