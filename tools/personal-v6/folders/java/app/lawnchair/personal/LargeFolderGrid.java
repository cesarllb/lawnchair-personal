package app.lawnchair.personal;

import static app.lawnchair.personal.FolderPattern.*;

/** One page of direct targets. Drawing, notification dots and touch all use these slots. */
public final class LargeFolderGrid {
    // (center x, center y, icon side) in the padded content rectangle.
    private static final float[] COMB = {
            .5f,.19f,.273f, .19f,.39f,.273f, .81f,.39f,.273f,
            .5f,.59f,.273f, .19f,.79f,.273f, .81f,.79f,.273f};
    private static final float[] LOBES = {
            .25f,.225f,.29f, .75f,.225f,.29f, .333f,.502f,.244f, .667f,.502f,.244f, .5f,.756f,.21f};
    private static final float[] POINTS = {
            .5f,.20f,.238f, .20f,.5f,.238f, .80f,.5f,.238f, .5f,.80f,.238f};
    private static final float[] LEAD = {
            .5f,.34f,.59f, .19f,.59f,.30f, .81f,.59f,.30f, .5f,.747f,.30f};
    private static final float[] CARDS = {
            .75f,.75f,.475f, .5f,.5f,.475f, .25f,.25f,.475f};
    private static final float[] WIDE_CARDS = {
            .795f,.638f,.65f, .5f,.5f,.65f, .205f,.362f,.65f};

    private final int kind, capacity, start, pages, visible, slots;
    private final int cols, rows;
    private final Viewport viewport;
    private final boolean vertical, wide;
    private final float[] layout;
    private float width, height, rotation = Float.NaN;

    public LargeFolderGrid(int remaining) { this(ONE_UI, 2, 2, remaining, 0); }

    LargeFolderGrid(int pattern, int w, int h, int count, int page) {
        this(pattern, w, h, count, page, null);
    }

    /** All visible blocks share the same fractional position, in content heights. */
    static final class Viewport {
        float offset;
        final float step;
        Viewport(boolean singleRow) { step = singleRow ? .5f : 1f; }
        float shift(int block) { return (block - offset) * step; }
    }

    static int tracks(int span) { return span <= 1 ? 1 : span + 1; }

    LargeFolderGrid(int pattern, int w, int h, int count, int page, Viewport window) {
        kind = pattern;
        viewport = window;
        vertical = w < h;
        wide = w >= 2 && h == 1;
        width = w;
        height = h;
        cols = kind == ONE_UI ? 3 : tracks(w);
        rows = kind == ONE_UI ? 3 : tracks(h);
        capacity = kind == CLASSIC && window != null ? cols * rows : FolderPattern.capacity(kind, w, h);
        // Only One UI reserves its last tile for grouped overflow. Other
        // layouts have a page indicator and every visible icon opens an app.
        int stride = kind == ONE_UI && window == null ? 8 : capacity;
        int blocks = kind == RADIAL ? 1 : 1 + (Math.max(0, count - capacity) + stride - 1) / stride;
        pages = window == null ? blocks : 1;
        start = Math.max(0, Math.min(blocks - 1, page)) * stride;
        int remaining = Math.max(0, count - start);
        slots = Math.min(capacity, remaining);
        visible = remaining > capacity ? stride : slots;
        switch (kind) {
            case RADIAL: layout = new float[capacity * 3]; setRotation(0); break;
            case HONEYCOMB: layout = COMB; break;
            case HEART: layout = LOBES; break;
            case ARC: layout = new float[capacity * 3]; placeArch(); break;
            case DIAMOND: layout = POINTS; break;
            case FEATURE: layout = LEAD; break;
            case STACK: layout = wide ? WIDE_CARDS : CARDS; break;
            default: layout = null;
        }
    }

    public int pageCount() { return pages; }
    public int start() { return start; }
    public int visibleCount() { return visible; }
    public int slotCount() { return slots; }

    /** Absolute clockwise angle. Only centers orbit, so labels and icons stay upright. */
    public void setRotation(float radians) {
        if (kind != RADIAL || radians == rotation || !Float.isFinite(radians)) return;
        rotation = radians;
        for (int i = 0; i < visible; ++i) {
            double angle = radians + i * (Math.PI * 2 / visible);
            layout[i * 3] = .5f + .357f * (float) Math.sin(angle);
            layout[i * 3 + 1] = .5f - .357f * (float) Math.cos(angle);
            layout[i * 3 + 2] = .248f;
        }
    }

    /** Draw back to front. Hit testing does the opposite, starting at slot zero. */
    public int drawSlot(int drawIndex) {
        return kind == FEATURE || kind == STACK ? slots - 1 - drawIndex : drawIndex;
    }

    // The centerline is an ellipse through the centers of the two round caps.
    // Recover the plate from the padded cells, then store the same coordinates
    // for drawing, badges and hit testing. Partial rows always stay symmetric.
    private void placeArch() {
        float side = Math.min(width, height);
        if (side <= 0) return;
        float inset = side * (.052f / .896f);
        float w = width + 2 * inset, h = height + 2 * inset;
        float radius = archRadius(w, h), rise = archRise(w, h);
        float span = w * .5f - radius;
        // Flattening a semicircle would bunch the outer pairs together.
        // Gradually move the shoulders towards the center for wide layouts.
        float spread = Math.min(.707107f, .5f + .207107f * rise / span);
        for (int slot = 0; slot < Math.max(1, visible); slot++) {
            // Odd counts start at the apex. Each remaining pair reads left to right.
            int pair = slot - visible % 2;
            float x = visible == 4 ? .5f : spread;
            if (pair < 0) x = 0;
            else if (pair >= 2 || visible == 3) x = 1;
            if (pair % 2 == 0) x = -x;
            float y = (float) Math.sqrt(1 - x * x);
            layout[slot * 3] = .5f + span * x / width;
            layout[slot * 3 + 1] = .5f + rise * (.5f - y) / height;
            layout[slot * 3 + 2] = 1.25f * radius / side;
        }
    }

    private int anchor(int slot) {
        if (visible == 2) {
            if (kind == DIAMOND) return slot + 1;
            if (kind == HONEYCOMB || kind == FEATURE) return slot * 3;
        }
        if (visible == 3 && kind == HEART && slot == 2) return 4;
        return slot;
    }

    private float position(int slot, boolean x) {
        if (layout != null) return layout[anchor(slot) * 3 + (x ? 0 : 1)];
        if (kind == ONE_UI || kind == CLASSIC && viewport != null) {
            return ((x ? slot % cols : slot / cols) + .5f) / (x ? cols : rows);
        }
        if (trio(kind)) {
            boolean top = visible != 2 && slot == 0;
            if (!x) return kind == CIRCLE ? (top ? .212f : .644f) : (top ? .218f : .774f);
            if (top) return .5f;
            float offset = kind == CIRCLE ? .257f : .278f;
            return .5f + (slot == visible - 1 ? offset : -offset);
        }
        boolean along = vertical != x;
        if (kind == CAPSULE) return along ? .5f + (slot - (visible - 1) * .5f) / capacity : .5f;
        if (visible == 1) return .5f;
        if (slot == 0) return along ? .268f : .5f;
        if (visible <= 3) {
            if (along) return .77f;
            if (visible == 2) return .5f;
            return slot == 1 ? .302f : .698f;
        }
        // Read the small group in row order in both orientations.
        if (visible == 4 && slot == 3) return x ? (vertical ? .5f : .77f) : (vertical ? .889f : .698f);
        int track = x ? (slot - 1) % 2 : (slot - 1) / 2;
        return along ? .655f + track * .234f : .302f + track * .396f;
    }

    public float centerX(int slot, boolean rtl) {
        float x = position(slot, true);
        // A rotating ring and the diagonal stack use physical, not reading-order axes.
        return rtl && kind != RADIAL && kind != STACK ? 1 - x : x;
    }

    public float centerY(int slot) { return position(slot, false); }

    public float iconSize(float w, float h) {
        boolean resize = width != w || height != h;
        width = Math.max(0, w);
        height = Math.max(0, h);
        if (kind == ARC && resize) placeArch();
        return sizeAt(0);
    }

    public float sizeAt(int slot) {
        float original = baseSize(slot);
        if (viewport == null) return original;
        // Shrink at the viewport edges instead of cropping a stationary icon.
        float y = viewport.shift(start / capacity) + centerY(slot);
        float room = Math.min(y, 1f - y) * height * 2;
        // A single horizontal row cross-scales into the next row. Their
        // available heights always sum to the viewport, including mid-drag.
        if (viewport.step < 1) room *= .94f;
        return Math.max(0f, Math.min(original, room));
    }

    private float baseSize(int slot) {
        float side = Math.min(width, height);
        if (kind == CLASSIC && viewport != null) return Math.min(width / cols, height / rows) * .83f;
        if (layout != null) {
            if (wide && kind == STACK) return Math.min(width * .365f, height * .65f);
            return layout[anchor(slot) * 3 + 2] * side;
        }
        if (kind == ONE_UI) return side * (.83f / 3);
        if (trio(kind)) return side * (kind == TRIANGLE ? .296f : .306f);
        float along = vertical ? height : width;
        float across = vertical ? width : height;
        if (kind == CAPSULE) return Math.min(along / capacity * .84f, across * .85f);
        if (slot == 0) return Math.min(along * .47f, across * .78f);
        return Math.min(along * (visible <= 3 ? .288f : .207f), across * .334f);
    }

    public int indexAt(float x, float y, boolean rtl) {
        if (!(x >= 0 && x < 1 && y >= 0 && y < 1)) return -1;
        int target = slotAt(x, y, rtl);
        if (viewport == null || target < 0) return target;
        // Don't launch a sliver or an invisible row beyond the edge.
        float size = sizeAt(target);
        float original = baseSize(target);
        if (size < original * .5f) return -1;
        if (size < original && (Math.abs(x - centerX(target, rtl)) * width > .62f * size
                || Math.abs(y - centerY(target)) * height > .62f * size)) return -1;
        return target;
    }

    private int slotAt(float x, float y, boolean rtl) {
        if (kind == ONE_UI || kind == CLASSIC && viewport != null) {
            int col = (int) (x * cols);
            int slot = (int) (y * rows) * cols + (rtl ? cols - 1 - col : col);
            return slot < visible ? slot : -1;
        }
        if (layout != null) return targetAt(x, y, rtl);
        // On touch before the first draw the positions are already known.
        // Keep the middle and padding free for opening the whole folder.
        if (trio(kind) && Math.hypot(x - .5, y - hubY(kind)) < .115) return -1;
        int hit = -1;
        float closest = Float.MAX_VALUE;
        for (int i = 0; i < visible; ++i) {
            float dx = Math.abs(x - centerX(i, rtl)), dy = Math.abs(y - centerY(i));
            float along = vertical ? dy : dx, across = vertical ? dx : dy;
            if (trio(kind)) {
                if (Math.max(dx, dy) > .183f) continue;
            } else if (kind == CAPSULE) {
                if (along > .49f / capacity || across > .47f) continue;
            } else if (i == 0) {
                if (along > .26f || across > .415f) continue;
            } else if (along > (visible <= 3 ? .17f : .116f) || across > .19f) continue;
            float d = dx * dx + dy * dy;
            if (d < closest) { closest = d; hit = i; }
        }
        return hit;
    }

    private int targetAt(float x, float y, boolean rtl) {
        if (kind == RADIAL && Math.hypot(x - .5, y - .5) <= .18) return -1;
        float best = Float.MAX_VALUE;
        int hit = -1;
        for (int i = 0; i < visible; i++) {
            float dx = (x - centerX(i, rtl)) * width;
            float dy = (y - centerY(i)) * height;
            float d = dx * dx + dy * dy;
            float side = sizeAt(i);
            if (side <= 0) continue;
            // Rounded icon corners reveal the next card. Do not expand the
            // foreground hit region onto an exposed part of a smaller icon.
            if (kind == STACK || kind == FEATURE) {
                float u = Math.max(0, Math.abs(dx) - .26f * side);
                float v = Math.max(0, Math.abs(dy) - .26f * side);
                if (u * u + v * v <= .24f * .24f * side * side) return i;
            }
            float distance = d / (side * side);
            if (distance < best && distance <= .43f) {
                best = distance;
                hit = i;
            }
        }
        return hit;
    }

    static float hubY(int kind) { return kind == TRIANGLE ? .57f : .5f; }
}
