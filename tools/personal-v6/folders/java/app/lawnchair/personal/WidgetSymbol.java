package app.lawnchair.personal;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** Small monochrome vectors for the widget controls. Heights share a baseline. */
final class WidgetSymbol extends Drawable {
    static final int PLUS = 5, DONE = 6, REPLACE = 7, REMOVE = 8, EMPTY = 9, OFF = 10, WINDOW = 11;
    static final int STAR = 12, CALL = 13, SMS = 14, CHAT = 15;
    private final int kind, size;
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);

    WidgetSymbol(int kind, int color, int size) {
        this.kind = kind;
        this.size = size;
        setBounds(0, 0, size, size);
        ink.setColor(color);
        ink.setStrokeWidth(1.85f);
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeCap(Paint.Cap.ROUND);
        ink.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override public void draw(Canvas c) {
        Rect box = getBounds();
        int save = c.save();
        c.translate(box.left, box.top);
        c.scale(box.width() / 24f, box.height() / 24f);
        switch (kind) {
            case 0: // Automatic height
                c.drawLine(4, 2.5f, 20, 2.5f, ink);
                c.drawLine(4, 21.5f, 20, 21.5f, ink);
                c.drawLine(12, 6, 12, 18, ink);
                c.drawLine(9, 9, 12, 6, ink);
                c.drawLine(15, 9, 12, 6, ink);
                c.drawLine(9, 15, 12, 18, ink);
                c.drawLine(15, 15, 12, 18, ink);
                break;
            case PLUS:
                c.drawLine(5, 12, 19, 12, ink);
                c.drawLine(12, 5, 12, 19, ink);
                break;
            case DONE:
                c.drawLine(4, 12, 9.5f, 17.5f, ink);
                c.drawLine(9.5f, 17.5f, 20, 7, ink);
                break;
            case REPLACE:
                for (int i = 0; i < 2; i++) {
                    c.drawLine(4, 8, 20, 8, ink);
                    c.drawLine(16, 4, 20, 8, ink);
                    c.drawLine(16, 12, 20, 8, ink);
                    c.rotate(180, 12, 12);
                }
                break;
            case REMOVE:
                c.drawLine(3.5f, 6, 20.5f, 6, ink);
                c.drawLine(9, 3, 15, 3, ink);
                c.drawRoundRect(6, 6, 18, 21, 2.5f, 2.5f, ink);
                c.drawLine(10, 10, 10, 17, ink);
                c.drawLine(14, 10, 14, 17, ink);
                break;
            case OFF:
                c.drawCircle(12, 12, 9, ink);
                c.drawLine(5.7f, 5.7f, 18.3f, 18.3f, ink);
                break;
            case STAR:
                Path star = new Path();
                for (int n = 0; n < 10; n++) {
                    double angle = n * Math.PI / 5;
                    float radius = n % 2 == 0 ? 10 : 5;
                    float x = 12 + radius * (float)Math.sin(angle);
                    float y = 12 - radius * (float)Math.cos(angle);
                    if (n == 0) star.moveTo(x, y);
                    else star.lineTo(x, y);
                }
                star.close();
                c.drawPath(star, ink);
                break;
            case SMS:
                Path message = new Path();
                message.moveTo(3, 21);
                message.lineTo(3, 6);
                message.quadTo(3, 3, 6, 3);
                message.lineTo(18, 3);
                message.quadTo(21, 3, 21, 6);
                message.lineTo(21, 14);
                message.quadTo(21, 17, 18, 17);
                message.lineTo(8, 17);
                message.close();
                c.drawPath(message, ink);
                c.drawLine(8, 8, 16, 8, ink);
                c.drawLine(8, 12, 13, 12, ink);
                break;
            case CHAT:
            case CALL:
                if (kind == CHAT) {
                    c.drawArc(2.5f, 2, 22, 21.5f, 120, 300, false, ink);
                    c.drawLine(3.8f, 16.6f, 2, 22, ink);
                    c.drawLine(2, 22, 7.4f, 20.2f, ink);
                    c.scale(.58f, .58f, 12, 12);
                }
                Path receiver = new Path();
                receiver.moveTo(5, 3);
                receiver.lineTo(8, 3);
                receiver.lineTo(10, 8);
                receiver.lineTo(8, 10);
                receiver.quadTo(9.8f, 14.2f, 14, 16);
                receiver.lineTo(16, 14);
                receiver.lineTo(21, 16);
                receiver.lineTo(21, 19);
                receiver.quadTo(21, 21, 19, 21);
                receiver.cubicTo(11, 21, 3, 13, 3, 5);
                receiver.quadTo(3, 3, 5, 3);
                c.drawPath(receiver, ink);
                break;
            case WINDOW:
                c.drawRoundRect(2, 4, 22, 20, 3, 3, ink);
                c.drawLine(2, 9, 22, 9, ink);
                c.drawLine(6, 6.5f, 7, 6.5f, ink);
                break;
            case EMPTY:
                c.drawRoundRect(2, 3, 10, 11, 2.4f, 2.4f, ink);
                c.drawRoundRect(2, 15, 21, 21, 2.4f, 2.4f, ink);
                c.drawLine(14, 7, 22, 7, ink);
                c.drawLine(18, 3, 18, 11, ink);
                break;
            default:
                float top = 18 - 4 * kind;
                c.drawRoundRect(4, top, 20, 21, 2.25f, 2.25f, ink);
                c.drawLine(8, top + 3.5f, 13, top + 3.5f, ink);
                break;
        }
        c.restoreToCount(save);
    }

    @Override public int getIntrinsicHeight() { return size; }
    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    @Override public void setAlpha(int a) { ink.setAlpha(a); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter f) { ink.setColorFilter(f); invalidateSelf(); }
}
