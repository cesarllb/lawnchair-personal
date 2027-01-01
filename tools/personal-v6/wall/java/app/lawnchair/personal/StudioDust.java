package app.lawnchair.personal;

import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.Random;

/** Fixed batches of round points, one draw per depth and twinkle phase. */
public final class StudioDust {
    private final float[][] points = new float[8][];
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int accent;
    private final float opacity, size, movement;

    public StudioDust(float w, float h, int count, float phase, float size, float opacity,
            float movement, int accent) {
        this.opacity = opacity;
        this.size = size;
        this.movement = movement;
        this.accent = accent;
        paint.setStrokeCap(Paint.Cap.ROUND);
        Random random = new Random(Float.floatToIntBits(phase));
        for (int i = 0; i < points.length; i++) {
            float[] xy = points[i] = new float[2 * ((count + points.length - 1 - i) / points.length)];
            for (int j = 0; j < xy.length; j += 2) {
                xy[j] = w * random.nextFloat();
                xy[j + 1] = h * random.nextFloat();
            }
        }
    }

    public void draw(Canvas canvas, float time) {
        for (int i = 0; i < points.length; i++) {
            float depth = (i % 4) / 3f;
            float phase = i * 2.4f;
            paint.setStrokeWidth(size * (.66f + depth * 1.16f));
            paint.setColor(i % 3 == 0 ? accent : 0xfff6f5ff);
            paint.setAlpha(Math.round(255 * opacity * (.35f + depth * .27f
                    + .18f * (float) Math.sin(phase + time * 1.18f))));
            int save = canvas.save();
            canvas.translate(movement * 3 * (float) Math.sin(phase + time * .45f),
                    movement * 5 * (float) Math.cos(phase + time * .56f));
            canvas.drawPoints(points[i], paint);
            canvas.restoreToCount(save);
        }
    }
}
