package app.lawnchair.personal;

import android.graphics.Path;
import android.graphics.RectF;

/** The rounded hull of three equal circles. Start at the tip, clockwise.
 * The same tangent points are used for the background, blur and ornaments. */
final class FolderTriangle {
    private static final float R = .235f, D = .5f - R;
    private static final float ANGLE = (float) Math.atan(.5);
    private static final float DEGREES = (float) Math.toDegrees(ANGLE);
    private static final float TIP = (float) (Math.PI / 2 - ANGLE) * R;
    private static final float SLOPE = (float) Math.sqrt(5) * D;
    private static final float BASE = (float) (Math.PI / 2 + ANGLE) * R;
    private static final float HALF = TIP + SLOPE + BASE + D;
    static final float CORNER = (TIP + SLOPE + BASE / 2) / (2 * HALF);
    private final RectF arc = new RectF();
    float x, y;

    void path(Path path, float cx, float cy, float side) {
        path.rewind();
        float d = D * side, r = R * side;
        arc.set(cx - r, cy - d - r, cx + r, cy - d + r);
        path.arcTo(arc, -180 + DEGREES, 180 - 2 * DEGREES, true);
        arc.set(cx + d - r, cy + d - r, cx + d + r, cy + d + r);
        path.arcTo(arc, -DEGREES, 90 + DEGREES, false);
        arc.set(cx - d - r, cy + d - r, cx - d + r, cy + d + r);
        path.arcTo(arc, 90, 90 + DEGREES, false);
        path.close();
    }

    void at(float t, float side) {
        float u = t - (float) Math.floor(t);
        float s = Math.min(u, 1 - u) * 2 * HALF;
        if (s < TIP) {
            x = R * (float) Math.sin(s / R);
            y = -D - R * (float) Math.cos(s / R);
        } else if (s < TIP + SLOPE) {
            float f = (s - TIP) / SLOPE;
            x = D * f + R * (float) Math.cos(ANGLE);
            y = D * (2 * f - 1) - R * (float) Math.sin(ANGLE);
        } else if (s < HALF - D) {
            float a = (s - TIP - SLOPE) / R - ANGLE;
            x = D + R * (float) Math.cos(a);
            y = D + R * (float) Math.sin(a);
        } else {
            x = HALF - s;
            y = .5f;
        }
        x *= u > .5f ? -side : side;
        y *= side;
    }
}
