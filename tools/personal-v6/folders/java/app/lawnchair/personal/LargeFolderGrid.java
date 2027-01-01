package app.lawnchair.personal;

import static app.lawnchair.personal.FolderPattern.*;

/** One page of direct targets. Drawing, notification dots and touch all use these slots. */
public final class LargeFolderGrid {
    private final int kind, capacity, start, pages, visible, slots;
    private final boolean vertical;
    private float width, height;

    public LargeFolderGrid(int remaining) { this(ONE_UI, 2, 2, remaining, 0); }

    LargeFolderGrid(int pattern, int w, int h, int count, int page) {
        kind = pattern;
        vertical = w < h;
        capacity = kind == ONE_UI ? 9 : kind == HERO ? 5 : kind == CAPSULE ? Math.max(w,h) + 1 : 3;
        // Only One UI reserves its last tile for grouped overflow. Other
        // layouts have a page indicator and every visible icon opens an app.
        int stride = kind == ONE_UI ? 8 : capacity;
        pages = 1 + (Math.max(0, count - capacity) + stride - 1) / stride;
        start = Math.max(0, Math.min(pages - 1, page)) * stride;
        int remaining = Math.max(0, count - start);
        slots = Math.min(capacity, remaining);
        visible = remaining > capacity ? stride : slots;
    }

    public int pageCount() { return pages; }
    public int start() { return start; }
    public int visibleCount() { return visible; }
    public int slotCount() { return slots; }

    private float position(int slot, boolean x) {
        if (kind == ONE_UI) return ((x ? slot % 3 : slot / 3) + .5f) / 3;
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
        return rtl ? 1 - x : x;
    }

    public float centerY(int slot) { return position(slot, false); }

    public float iconSize(float w, float h) {
        width = Math.max(0, w);
        height = Math.max(0, h);
        return sizeAt(0);
    }

    public float sizeAt(int slot) {
        float side = Math.min(width, height);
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
        if (kind == ONE_UI) {
            int col = (int) (x * 3);
            int slot = (int) (y * 3) * 3 + (rtl ? 2 - col : col);
            return slot < visible ? slot : -1;
        }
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

    static float hubY(int kind) { return kind == TRIANGLE ? .57f : .5f; }
}
