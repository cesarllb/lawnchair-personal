package app.lawnchair.personal;

import android.graphics.Path;
import android.graphics.RectF;

import static app.lawnchair.personal.FolderPattern.*;

/** Normalized cubic outlines shared by the clip, fill, rim, editor and Studio. */
final class FolderSilhouette {
    private static final Outline COMB = rounded(.21f,
            .5f,0, .6f,0, .7f,.2f, .9f,.2f, 1,.4f, .9f,.6f, 1,.8f, .9f,1,
            .7f,1, .6f,.8f, .4f,.8f, .3f,1, .1f,1, 0,.8f, .1f,.6f, 0,.4f,
            .1f,.2f, .3f,.2f, .4f,0);

    private static final Outline LOBES = new Outline(
            .5f,.135f,
            .54f,.135f, .565f,0, .742f,0,
            .89f,0, 1,.116f, 1,.29f,
            1,.526f, .752f,.801f, .559f,.967f,
            .516f,1.005f, .484f,1.005f, .441f,.967f,
            .248f,.801f, 0,.526f, 0,.29f,
            0,.116f, .11f,0, .258f,0,
            .435f,0, .46f,.135f, .5f,.135f);

    // Keep measured outlines for concurrent desktop, popup and editor sizes.
    private static final Outline[] ARCHES = new Outline[4];
    private static int nextArch;

    private static Outline arch(float width, float height) {
        float aspect = height > 0 && width > 0 ? width / height : 1;
        for (Outline cached : ARCHES) {
            if (cached != null && cached.aspect == aspect) return cached;
        }
        float r = archRadius(aspect, 1), rise = archRise(aspect, 1);
        float rx = r / aspect, y = .5f + rise * .5f;
        float top = y - rise - r, inner = top + 2 * r;
        // Quarter ellipses with circular end caps in screen pixels. All eight
        // segments have matching tangents, including the inner return curve.
        float k = .55228475f, dx = k * (.5f - 2 * rx);
        float outerY = y - k * (rise + r), innerY = y - k * (rise - r);
        float edge = rx * (1 - k), back = rx * (1 + k);
        Outline outline = new Outline(aspect, new float[]{
                .5f,top,
                .5f+.5f*k,top, 1,outerY, 1,y,
                1,y+k*r, 1-edge,y+r, 1-rx,y+r,
                1-back,y+r, 1-2*rx,y+k*r, 1-2*rx,y,
                1-2*rx,innerY, .5f+dx,inner, .5f,inner,
                .5f-dx,inner, 2*rx,innerY, 2*rx,y,
                2*rx,y+k*r, back,y+r, rx,y+r,
                edge,y+r, 0,y+k*r, 0,y,
                0,outerY, .5f-.5f*k,top, .5f,top});
        ARCHES[nextArch++ & 3] = outline;
        return outline;
    }

    // The rounding trims a little off each vertex. Extend the control polygon
    // so the actual curve still reaches the four edges of its bounds.
    private static final Outline RHOMBUS = rounded(.18f,
            .5f,-.04945f, 1.04945f,.5f, .5f,1.04945f, -.04945f,.5f);

    private static final Outline LEAD = new Outline(
            .5f,0,
            .735f,0, .839f,.125f, .839f,.33f,
            .839f,.397f, 1,.355f, 1,.586f,
            1,.748f, .907f,.797f, .793f,.797f,
            .685f,.797f, .729f,.953f, .5f,.953f,
            .271f,.953f, .315f,.797f, .207f,.797f,
            .093f,.797f, 0,.748f, 0,.586f,
            0,.355f, .161f,.397f, .161f,.33f,
            .161f,.125f, .265f,0, .5f,0);

    private static final Outline CARDS = cards(.55f, .55f);
    private static final Outline WIDE_CARDS = cards(.46f, .745f);

    private static Outline cards(float x, float y) {
        float dx = (1 - x) / 2, dy = (1 - y) / 2;
        return rounded(.32f, 0,0, x,0, x,dy, x+dx,dy, x+dx,2*dy, 1,2*dy,
                1,1, 2*dx,1, 2*dx,y+dy, dx,y+dy, dx,y, 0,y);
    }

    static boolean custom(int kind) {
        return outline(kind, 1, 1) != null;
    }

    private static Outline outline(int kind, float w, float h) {
        switch (kind) {
            case HONEYCOMB: return COMB;
            case HEART: return LOBES;
            case ARC: return arch(w, h);
            case DIAMOND: return RHOMBUS;
            case FEATURE: return LEAD;
            case STACK: return w > h * 1.25f ? WIDE_CARDS : CARDS;
            default: return null;
        }
    }

    static void path(Path target, RectF plate, int kind) {
        float w = plate.width(), h = plate.height(), x = plate.left, y = plate.top;
        float[] p = outline(kind, w, h).curves;
        target.rewind();
        target.moveTo(x + w * p[0], y + h * p[1]);
        for (int i = 2; i < p.length; i += 6) {
            target.cubicTo(x + w * p[i], y + h * p[i + 1], x + w * p[i + 2],
                    y + h * p[i + 3], x + w * p[i + 4], y + h * p[i + 5]);
        }
        target.close();
    }

    /** Evaluate a point on the very same contour without rebuilding or measuring an Android Path. */
    static void at(int kind, float t, float halfWidth, float halfHeight, float[] xy) {
        Outline o = outline(kind, halfWidth, halfHeight);
        float distance = (t - (float) Math.floor(t)) * o.length[o.length.length - 1];
        int low = 0, high = o.length.length - 1;
        while (low + 1 < high) {
            int mid = (low + high) >>> 1;
            if (o.length[mid] < distance) low = mid; else high = mid;
        }
        float f = (distance - o.length[low]) / (o.length[high] - o.length[low]);
        xy[0] = (mix(o.x[low], o.x[high], f) * 2 - 1) * halfWidth;
        xy[1] = (mix(o.y[low], o.y[high], f) * 2 - 1) * halfHeight;
    }

    private static float mix(float a, float b, float t) { return a + t * (b - a); }

    /** Round every corner once at class load, including inward-facing ones. */
    private static Outline rounded(float trim, float... p) {
        int n = p.length;
        float[] curves = new float[2 + 6 * n];
        for (int axis = 0; axis < 2; axis++) {
            float last = curves[axis] = mix(p[axis], p[n - 2 + axis], trim);
            for (int i = 0; i < n; i += 2) {
                int j = 2 + 6 * i + axis;
                float corner = p[i + axis], next = p[(i + 2) % n + axis];
                float end = mix(corner, next, trim);
                curves[j] = mix(corner, last, 1f / 3);
                curves[j + 2] = mix(corner, end, 1f / 3);
                curves[j + 4] = end;
                last = mix(next, corner, trim);
                curves[j + 6] = mix(end, last, 1f / 3);
                curves[j + 8] = mix(end, last, 2f / 3);
                curves[j + 10] = last;
            }
        }
        return new Outline(curves);
    }

    private static final class Outline {
        private static final int STEPS = 16;
        final float[] curves, x, y, length;

        final float aspect;

        Outline(float... curves) { this(1, curves); }

        Outline(float aspect, float[] curves) {
            this.aspect = aspect;
            this.curves = curves;
            int n = (curves.length - 2) / 6 * STEPS + 1;
            x = new float[n];
            y = new float[n];
            length = new float[n];
            x[0] = curves[0];
            y[0] = curves[1];
            for (int i = 1; i < n; i++) {
                int k = (i - 1) / STEPS * 6;
                float u = ((i - 1) % STEPS + 1f) / STEPS;
                x[i] = cubic(k, u);
                y[i] = cubic(k + 1, u);
                length[i] = length[i - 1] + (float) Math.hypot(aspect * (x[i] - x[i - 1]), y[i] - y[i - 1]);
            }
        }

        private float cubic(int i, float t) {
            float u = 1 - t;
            return u * u * u * curves[i] + 3 * u * u * t * curves[i + 2]
                    + 3 * u * t * t * curves[i + 4] + t * t * t * curves[i + 6];
        }
    }

    private FolderSilhouette() {}
}
