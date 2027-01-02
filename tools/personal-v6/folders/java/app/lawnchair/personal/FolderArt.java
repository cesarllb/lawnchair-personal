package app.lawnchair.personal;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import app.lawnchair.studio.Decor;
import app.lawnchair.studio.Ornament;
import com.android.launcher3.model.data.FolderInfo;
import com.android.launcher3.model.data.WorkspaceItemInfo;

/** Folder-only artwork, shared by Studio, the open wheel and the editor. */
public final class FolderArt {
    static final int CLASSIC = 0, COVER = 1, EXPANDED = 2, ONE_UI = 3;
    static final int DOCK = 4, WHEEL = 5, DOCK_COVER = 6;
    static final int HERO = 7, CIRCLE = 8, TRIANGLE = 9, CAPSULE = 10;
    // Bit 0x10 is a mask modifier on compact folders, not a style id.
    static final int RADIAL = 11, HONEYCOMB = 12, HEART = 13, ARC = 14, DIAMOND = 15;
    static final int FEATURE = 32, STACK = 33;

    static int expandedShape(int kind) {
        switch (kind) {
            case FolderPattern.ONE_UI: return ONE_UI;
            case FolderPattern.HERO: return HERO;
            case FolderPattern.CIRCLE: return CIRCLE;
            case FolderPattern.TRIANGLE: return TRIANGLE;
            case FolderPattern.CAPSULE: return CAPSULE;
            case FolderPattern.RADIAL: return RADIAL;
            case FolderPattern.HONEYCOMB: return HONEYCOMB;
            case FolderPattern.HEART: return HEART;
            case FolderPattern.ARC: return ARC;
            case FolderPattern.DIAMOND: return DIAMOND;
            case FolderPattern.FEATURE: return FEATURE;
            case FolderPattern.STACK: return STACK;
            default: return EXPANDED;
        }
    }

    private static int silhouette(int shape) {
        switch (shape) {
            case HONEYCOMB: return FolderPattern.HONEYCOMB;
            case HEART: return FolderPattern.HEART;
            case ARC: return FolderPattern.ARC;
            case DIAMOND: return FolderPattern.DIAMOND;
            case FEATURE: return FolderPattern.FEATURE;
            case STACK: return FolderPattern.STACK;
            default: return 0;
        }
    }

    private static final float TAU = (float) (Math.PI * 2);
    private static final ThreadLocal<FolderArt> BRUSH = new ThreadLocal<FolderArt>() {
        @Override protected FolderArt initialValue() { return new FolderArt(); }
    };

    public static int shape(FolderInfo info) {
        if (info == null) return CLASSIC;
        boolean dock = info.container == -101;
        boolean expanded = !dock && (info.spanX > 1 || info.spanY > 1);
        if (expanded) return expandedShape(FolderLook.format(info));
        boolean cover = info.hasOption(0x10) && !info.getContents().isEmpty()
                && info.getContents().get(0) instanceof WorkspaceItemInfo;
        return dock ? (cover ? DOCK_COVER : DOCK) : (cover ? COVER : CLASSIC);
    }

    public static float rounding(int shape) {
        if ((shape & 16) != 0) return .5f;
        switch (shape) {
            case CIRCLE:
            case CAPSULE:
            case RADIAL:
            case WHEEL: return .5f;
            case EXPANDED: return .17f;
            case HONEYCOMB:
            case HEART:
            case ARC:
            case DIAMOND:
            case FEATURE:
            case STACK:
            case HERO:
            case TRIANGLE:
            case ONE_UI: return .215f;
            case COVER:
            case DOCK_COVER: return .29f;
            default: return .36f;
        }
    }

    public static void draw(Canvas canvas, RectF bounds, int shape, int baseColor, Decor decor,
                            float seconds, float rotationRadians) {
        if (decor == null || decor.getType() == Ornament.NONE || decor.getIntensity() <= 0 ||
                bounds == null || bounds.width() < 2 || bounds.height() < 2) return;
        FolderArt brush = BRUSH.get();
        int save = canvas.save();
        try {
            canvas.translate(bounds.centerX(), bounds.centerY());
            if (shape == WHEEL && decor.getAnimate()) canvas.rotate(rotationRadians * (360 / TAU));
            brush.paint(canvas, bounds, shape, baseColor, decor, decor.getAnimate() ? seconds : 0);
        } finally {
            canvas.restoreToCount(save);
        }
    }

    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path sparkle = new Path();
    private final FolderTriangle triangle = new FolderTriangle();
    private final Path outline = new Path();
    private final Path diamond = new Path();
    private final RectF frame = new RectF();
    private final FolderContour edge = new FolderContour();
    private float unit, strength, pulse, time, spread;
    private int tint, light, shade, shape, pattern;
    private final float[] sample = new float[2];
    private boolean dock, wheel, expanded;

    private FolderArt() {
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeJoin(Paint.Join.ROUND);
        sparkle.moveTo(0, -1);
        sparkle.cubicTo(.12f, -.29f, .18f, -.17f, .84f, 0);
        sparkle.cubicTo(.18f, .17f, .12f, .29f, 0, 1);
        sparkle.cubicTo(-.12f, .29f, -.18f, .17f, -.84f, 0);
        sparkle.cubicTo(-.18f, -.17f, -.12f, -.29f, 0, -1);
        sparkle.close();
        diamond.moveTo(0, -1);
        diamond.lineTo(.8f, 0);
        diamond.lineTo(0, 1);
        diamond.lineTo(-.8f, 0);
        diamond.close();
    }

    private static int blend(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int blue = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xff000000 | r << 16 | g << 8 | blue;
    }

    private void paint(Canvas c, RectF b, int kind, int color, Decor d, float seconds) {
        float radius = rounding(kind);
        kind &= ~16;
        shape = kind;
        pattern = silhouette(kind);
        dock = kind == DOCK || kind == DOCK_COVER;
        wheel = kind == WHEEL;
        expanded = kind == EXPANDED || kind == ONE_UI || kind >= HERO;
        float side = Math.min(b.width(), b.height());
        float density = c.getDensity() > 0 ? c.getDensity() / 160f : 1;
        // The expanded plate has a 4% margin. Reserve the lower edge for the
        // label and keep the wheel's artwork in its 9 dp rim, behind the apps.
        // A small preview still needs legible petals and points. Bound this
        // minimum by the size of the plate so narrow swatches don't overflow.
        float scale = side / (wheel ? 172 : expanded ? 78 : 48);
        float minimum = Math.min(side / (wheel ? 66 : 38), .78f * density);
        unit = Math.min(Math.max(minimum, scale), density * (wheel ? 1.12f : 1.42f));
        if (dock) unit *= .79f;
        spread = Math.max(0, Math.min(100, d.getSpacing())) * .01f;
        boolean cover = kind == COVER || kind == DOCK_COVER;
        float gap = wheel ? -(4.55f + 1.65f * spread) * unit
                : expanded ? (.9f + 1.35f * spread) * unit
                : ((cover ? 2.1f : 1.35f) + (dock ? 3.6f : 4.65f) * spread) * unit;
        float width = wheel ? side : b.width(), height = wheel ? side : b.height();
        edge.set(width + 2 * gap, height + 2 * gap, side * radius + gap);
        strength = Math.min(100, d.getIntensity()) * .01f;
        time = seconds;
        pulse = (float) Math.sin(time * 1.85f);
        tint = d.getColor() != 0 ? d.getColor() : (color != 0 ? color : 0xff9684ff);
        light = blend(tint, 0xffffffff, .77f);
        shade = blend(tint, 0xff100b2a, .68f);
        Ornament type = d.getType();
        if (type == Ornament.HALO) halo(c);
        else if (type == Ornament.FRAME) bezel(c);
        else if (type == Ornament.WAVES) waves(c);
        else garland(c, type);
    }

    private Paint ink(int color, float opacity, float width) {
        pen.setColor(color);
        pen.setAlpha(Math.max(0, Math.min(255, Math.round(255 * opacity * strength))));
        pen.setStyle(width == 0 ? Paint.Style.FILL : Paint.Style.STROKE);
        if (width != 0) pen.setStrokeWidth(width * unit);
        return pen;
    }

    private void line(Canvas c, float offset, int color, float alpha, float thickness) {
        float x = edge.halfWidth + offset * unit, y = edge.halfHeight + offset * unit;
        if (pattern != 0) {
            frame.set(-x, -y, x, y);
            FolderSilhouette.path(outline, frame, pattern);
            c.drawPath(outline, ink(color, alpha, thickness));
            return;
        }
        if (shape == TRIANGLE) {
            triangle.path(outline, 0, 0, 2 * Math.min(x, y));
            c.drawPath(outline, ink(color, alpha, thickness));
            return;
        }
        float r = Math.max(0, edge.radius + offset * unit);
        c.drawRoundRect(-x, -y, x, y, r, r, ink(color, alpha, thickness));
    }

    private void halo(Canvas c) {
        float breath = .93f + pulse * .12f;
        for (int i = 4; i > 0; --i) {
            line(c, 0, tint, .22f - .039f * i, (1.8f + i * (expanded || wheel ? 1.42f : 2.1f)) * breath);
        }
        line(c, 0, tint, .92f, 2.1f);
        line(c, 0, light, .84f + .13f * pulse, .82f);
        comet(c, time * .071f + .84f, dock ? 3 : 6);
    }

    private void point(float t) {
        if (pattern != 0) {
            FolderSilhouette.at(pattern, t, edge.halfWidth, edge.halfHeight, sample);
            edge.x = sample[0];
            edge.y = sample[1];
            return;
        }
        if (shape != TRIANGLE) {
            edge.at(t);
            return;
        }
        triangle.at(t, 2 * Math.min(edge.halfWidth, edge.halfHeight));
        edge.x = triangle.x;
        edge.y = triangle.y;
    }

    private void comet(Canvas c, float head, int length) {
        float stride = unit * 2.1f / (4 * edge.quarter);
        for (int i = 0; i < length; i++) {
            point(head - i * stride);
            float power = 1 - i / (float) length;
            c.drawCircle(edge.x, edge.y, unit * (1.35f * power + .36f), ink(0xffffffff, power, 0));
        }
    }

    private void bezel(Canvas c) {
        line(c, 0, shade, .58f, 3.45f);
        line(c, 0, tint, 1, 2.55f);
        line(c, -.42f, light, .9f, .77f);
        if (!dock) line(c, wheel ? -1.85f : 1.76f, light, .39f + .12f * pulse, .62f);
        if (shape == TRIANGLE || pattern != 0) {
            comet(c, .08f + time * .05f, 5);
            return;
        }
        // Rounded corner highlights on plates, orbital segments on the wheel.
        float r = edge.radius;
        for (int i = 0; i < 4; i++) {
            if (dock && i % 2 != 0) continue;
            float x = (i == 0 || i == 3 ? -1 : 1) * (edge.halfWidth - r);
            float y = (i < 2 ? -1 : 1) * (edge.halfHeight - r);
            frame.set(x - r, y - r, x + r, y + r);
            float start = 180 + i * 90 + (wheel ? time * 14 : 14);
            c.drawArc(frame, start, wheel ? 48 : 62, false,
                    ink(0xffffffff, .72f + .20f * (float) Math.sin(time * 2 + i), 1.25f));
        }
    }

    private void waves(Canvas c) {
        float travel = wheel ? -4.1f : expanded ? 2.9f : dock ? 3.8f : 5.9f;
        line(c, 0, tint, .48f, 1.1f);
        for (int i = 0; i < 3; i++) {
            float step = (i + .36f + time * .61f) / 3;
            step -= (float) Math.floor(step);
            float alpha = (float) Math.sin(Math.PI * step);
            line(c, travel * (step - .22f), i == 1 ? light : tint, alpha * .99f, 1.64f - step * .7f);
        }
        comet(c, .69f + time * .042f, 4);
    }

    private void garland(Canvas c, Ornament type) {
        line(c, 0, tint, .61f, 1.36f);
        line(c, -.22f, light, .66f, .61f);
        int count = shape == TRIANGLE ? 3 : dock || shape == COVER || shape == CAPSULE ? 2
                : shape == HONEYCOMB ? 6 : wheel ? 8 : 4;
        float size = (wheel ? 3.6f : dock ? 3.85f : expanded ? 4.25f : 4.55f) * unit;
        for (int i = 0; i < count; ++i) {
            float progress;
            if (shape == TRIANGLE) progress = i == 0 ? 0 : i == 1 ? FolderTriangle.CORNER : 1 - FolderTriangle.CORNER;
            else if (pattern != 0) progress = (i + .5f) / count;
            else if (wheel) progress = (i + .5f) / count + time * .012f;
            else if (count == 2) progress = .88f - i * .5f;
            else if (shape == EXPANDED) progress = i * .25f;
            else {
                // Match the four actual corners even on non-square plates.
                progress = i % 2 == 0 ? i * .25f + edge.corner : (i + 1) * .25f - edge.corner;
            }
            float twinkle = (float) Math.sin(time * 2.48f + i * 2.4f);
            float s = size * (i % 2 == 0 && count > 2 ? .69f : 1) * (1 + .14f * twinkle);
            point(progress);
            float x = edge.x, y = edge.y;
            int saved = c.save();
            c.translate(x, y);
            c.rotate((type == Ornament.GEOMETRY ? 45 : 12) + twinkle * 11);
            if (type == Ornament.FLOWERS) flower(c, s);
            else {
                Path p = type == Ornament.STARS ? sparkle : diamond;
                c.scale(s, s);
                c.drawPath(p, ink(shade, .65f, .9f / s));
                c.drawPath(p, ink(i % 2 == 0 ? light : tint, 1, 0));
                c.scale(.54f, .54f);
                c.drawPath(p, ink(i % 2 == 0 ? tint : 0xffffffff, .98f, 0));
            }
            c.restoreToCount(saved);
            float delta = (s + 2.15f * unit) / (4 * edge.quarter);
            point(progress - delta);
            c.drawCircle(edge.x, edge.y, unit * .98f, ink(light, .91f, 0));
            point(progress + delta);
            c.drawCircle(edge.x, edge.y, unit * .82f, ink(tint, .93f, 0));
        }
        if (expanded && shape == EXPANDED) {
            // Extend the rhythm along the long edges without stretching any motif.
            boolean wide = edge.halfWidth > edge.halfHeight;
            float offset = Math.abs(edge.halfWidth - edge.halfHeight) * .46f / (4 * edge.quarter);
            if (offset > .035f) for (int i = 0; i < 4; ++i) {
                point((wide ? 0 : .25f) + (i / 2) * .5f + (i % 2 == 0 ? offset : -offset));
                c.drawCircle(edge.x, edge.y, unit * 1.31f, ink(light, .95f, 0));
            }
        }
    }

    private void flower(Canvas c, float size) {
        for (int i = 0; i < 5; ++i) {
            c.drawOval(-size * .34f, -size, size * .34f, 0, ink(i % 2 == 0 ? light : tint, .98f, 0));
            c.rotate(72);
        }
        c.drawCircle(0, 0, size * .35f, ink(shade, 1, 0));
        c.drawCircle(0, 0, size * .23f, ink(0xffffdfa2, 1, 0));
    }
}
