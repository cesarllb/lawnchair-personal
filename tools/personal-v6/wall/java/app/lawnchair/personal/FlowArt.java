package app.lawnchair.personal;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.List;

import app.lawnchair.studio.Design;
import app.lawnchair.studio.Kind;
import app.lawnchair.studio.Motion;
import app.lawnchair.studio.Target;

/** Geometry belongs to the Studio Page. All coordinates use its 360-unit short side. */
public final class FlowArt {
    private final Band[] bands;
    private final float movement, span;

    public FlowArt(float w, float h, float hue, float phase, Design design, List<Target> items) {
        movement = design.getMotion() == Motion.STATIC ? 0 : percent(design.getMovement());
        span = Math.max(w, h);
        int count = 3 + Math.round(3 * percent(design.getDensity()));
        float size = .58f + .88f * percent(design.getShape());
        float alpha = percent(design.getOpacity()) * (design.getGradient() ? 1f : .77f);
        bands = new Band[count];
        for (int i = 0; i < count; i++) {
            float depth = i / (float) (count - 1);
            bands[i] = new Band(w, h, hue, phase, size, alpha, depth, items);
        }
    }

    private static float percent(int value) {
        return Math.min(100, Math.max(0, value)) * .01f;
    }

    private static int tone(float hue, float saturation, float light, float alpha) {
        return Color.HSVToColor(Math.round(255 * alpha),
                new float[]{(hue % 360 + 360) % 360, saturation, light});
    }

    private static final class Band {
        final Path silk = new Path(), edge = new Path();
        final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        final float phase, level, range;

        Band(float w, float h, float hue, float seed, float size, float alpha, float depth,
                List<Target> items) {
            phase = seed + depth * 3.9f;
            level = h * (.18f + .65f * depth);
            range = (6 + 7 * depth) * size;
            float tilt = (float) Math.cos(seed) * .14f;
            float radius = (45 + 45 * depth) * size;
            float tint = hue - 32 + depth * 68;
            float x0 = tilt < 0 ? w : 0;
            float x1 = w - x0;
            fill.setShader(new LinearGradient(x0, level - radius, x1, level + radius,
                    new int[]{tone(tint + 24, .42f, 1, .14f * alpha),
                            tone(tint, .55f, 1, .82f * alpha),
                            tone(tint - 20, .76f, .83f, .36f * alpha),
                            tone(tint - 24, .73f, .42f, 0)},
                    new float[]{0, .32f, .65f, 1}, Shader.TileMode.CLAMP));
            rim.setStyle(Paint.Style.STROKE);
            rim.setStrokeWidth(.6f + .36f * size);
            rim.setShader(new LinearGradient(x1, 0, x0, 0,
                    new int[]{tone(tint, .27f, 1, .08f * alpha), tone(tint + 32, .09f, 1, .77f * alpha),
                            tone(tint - 16, .35f, 1, .21f * alpha)}, null, Shader.TileMode.CLAMP));

            // The far edge and the lip have different wavelengths, like folded fabric.
            int n = Math.min(64, Math.max(18, (int) (w / 17)));
            float step = (w + 80) / n;
            float[] top = new float[n + 1], bottom = new float[n + 1];
            for (int j = 0; j <= n; j++) {
                float x = j * step - 40, u = x / w;
                float y = level + h * (u - .5f) * tilt
                        + radius * (.69f * (float) Math.sin(4.5f * u + phase)
                        + .24f * (float) Math.cos(6.4f * u - seed + depth * 2));
                top[j] = bend(x, y, items);
                bottom[j] = top[j] + radius * (.83f + .71f * (float) Math.cos(5.6f * u - phase));
            }
            edge.moveTo(-40, top[0]);
            trace(edge, top, step, 0, 1);
            silk.set(edge);
            silk.lineTo(w + 40, bottom[n]);
            trace(silk, bottom, step, n, -1);
            silk.close();
        }

        private static float bend(float x, float y, List<Target> items) {
            float shift = 0;
            for (int i = 0; i < items.size(); i++) {
                Target target = items.get(i);
                if (target.getKind() != Kind.WIDGET && target.getKind() != Kind.FOLDER) continue;
                RectF r = target.getRect();
                float dx = Math.max(0, Math.abs(x - r.centerX()) - r.width() * .5f);
                float dy = y - r.centerY();
                // A continuous falloff keeps the lip smooth where it crosses
                // the centre of a widget and where two targets are adjacent.
                float v = dy / (r.height() * .5f + 54);
                float weight = Math.max(0, 1 - dx * dx / 14400 - v * v);
                shift += Math.min(64, r.height() * .54f) * v * weight * weight;
            }
            return y + Math.max(-62, Math.min(62, shift));
        }

        private static void trace(Path path, float[] y, float step, int start, int direction) {
            for (int i = start + direction; i >= 0 && i < y.length; i += direction) {
                float x = i * step - 40;
                path.quadTo(x - direction * step, y[i - direction],
                        x - direction * step * .5f, (y[i - direction] + y[i]) * .5f);
            }
            int end = direction > 0 ? y.length - 1 : 0;
            path.lineTo(end * step - 40, y[end]);
        }
    }

    /** Only transforms change between frames. A tap pushes each band as the wave reaches it. */
    public void draw(Canvas canvas, float time, float progress, float x, float y) {
        for (Band band : bands) {
            float dx = 0, dy = 0;
            if (movement > 0) {
                dx = 1.34f * (float) Math.sin(time * .36f + band.phase);
                dy = (float) Math.cos(time * .53f - band.phase);
                if (progress >= 0 && progress < 1) {
                    float distance = Math.abs(band.level - y) - progress * span * .7f;
                    float pulse = Math.max(0, 1 - Math.abs(distance) / 90)
                            * (float) Math.sin(Math.PI * progress);
                    dy += Math.copySign(1.5f * pulse, band.level - y);
                    dx += (x / span - .5f) * pulse;
                }
                dx *= movement * band.range;
                dy *= movement * band.range;
            }
            int save = canvas.save();
            canvas.translate(dx, dy);
            canvas.drawPath(band.silk, band.fill);
            canvas.drawPath(band.edge, band.rim);
            canvas.restoreToCount(save);
        }
    }
}
