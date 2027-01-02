package app.lawnchair.personal;

/** Geometry for one shortcut's widget group. Array indices are stable bindings, not ranks. */
final class WidgetGrid {
    static final int COLS = 12, STEP = 8, GAP = 8, MIN_H = 96, MAX_H = 816;
    private static final int MIN_W = 4, LIMIT = 6;
    // One spare row lets a fixed drag target split the available vertical space.
    static final int END = (LIMIT + 1) * (MAX_H + GAP) - GAP;

    private WidgetGrid() {}

    static final class Box {
        final int x, y, w, h;

        Box(int x, int y, int w, int h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        private Box at(int top) {
            return y == top ? this : new Box(x, top, w, h);
        }

        @Override public boolean equals(Object other) {
            if (!(other instanceof Box)) return false;
            Box b = (Box) other;
            return x == b.x && y == b.y && w == b.w && h == b.h;
        }

        @Override public int hashCode() {
            return ((x * 31 + y) * 31 + w) * 31 + h;
        }
    }

    private static int clamp(int value, int low, int high) {
        return Math.max(low, Math.min(value, high));
    }

    private static int snap(int dp) {
        return (dp + STEP / 2) / STEP * STEP;
    }

    private static Box normalize(Box b) {
        int w = clamp(b.w, MIN_W, COLS);
        int h = snap(clamp(b.h, MIN_H, MAX_H));
        int x = clamp(b.x, 0, COLS - w);
        int y = snap(clamp(b.y, 0, END - h));
        if (x == b.x && y == b.y && w == b.w && h == b.h) return b;
        return new Box(x, y, w, h);
    }

    private static boolean sameColumns(Box a, Box b) {
        return a.x < b.x + b.w && b.x < a.x + a.w;
    }

    // The view supplies the horizontal gutter inside each column span.
    private static boolean overlaps(Box a, Box b) {
        return sameColumns(a, b) && a.y < b.y + b.h + GAP && b.y < a.y + a.h + GAP;
    }

    static int height(Box[] boxes) {
        int end = 0;
        for (Box b : boxes) if (b != null) end = Math.max(end, b.y + b.h);
        return end;
    }

    /** Advance only as far as the next obstacle. Every pass clears at least one. */
    private static Box free(Box[] placed, Box b, boolean down) {
        for (;;) {
            int y = b.y;
            for (Box p : placed) {
                if (p == null || !overlaps(b, p)) continue;
                y = down ? Math.max(y, p.y + p.h + GAP) : Math.min(y, p.y - GAP - b.h);
            }
            if (y == b.y) return b;
            b = b.at(y);
        }
    }

    static Box[] arrange(Box[] desired, int[] defaults) {
        int n = desired == null ? defaults.length : desired.length;
        if (n > LIMIT) throw new IllegalArgumentException("Too many widgets");
        Box[] out = new Box[n];
        for (int i = 0; i < n; i++) {
            if (desired != null && desired[i] != null) out[i] = free(out, normalize(desired[i]), true);
        }
        int y = height(out);
        if (y > 0) y += GAP;
        for (int i = 0; i < n; i++) {
            if (out[i] != null) continue;
            // Round provider recommendations up so legacy widgets don't lose height.
            int dp = defaults != null && i < defaults.length ? defaults[i] : MIN_H;
            int h = (clamp(dp, MIN_H, MAX_H) + STEP - 1) / STEP * STEP;
            out[i] = new Box(0, y, COLS, h);
            y += h + GAP;
        }
        if (height(out) > END) {
            // An old layout may leave too little room for new widgets. Close
            // just the necessary gaps, from the bottom up, without changing order.
            int[] order = byTop(out);
            for (int i = n - 1; i >= 0; i--) {
                Box b = out[order[i]];
                int end = END;
                for (int j = i + 1; j < n; j++) {
                    Box p = out[order[j]];
                    if (sameColumns(b, p)) end = Math.min(end, p.y - GAP);
                }
                out[order[i]] = b.at(Math.min(b.y, end - b.h));
            }
        }
        return out;
    }

    private static int[] byTop(Box[] boxes) {
        int[] order = new int[boxes.length];
        for (int i = 0; i < boxes.length; i++) {
            int j = i;
            while (j > 0 && boxes[order[j - 1]].y > boxes[i].y) {
                order[j] = order[j - 1];
                j--;
            }
            order[j] = i;
        }
        return order;
    }

    /** Start is the arranged snapshot at DOWN. Never push an earlier MOVE's result again. */
    static Box[] drag(Box[] start, int active, Box requested) {
        if (start.length > LIMIT || active < 0 || active >= start.length)
            throw new IllegalArgumentException("Invalid widget slot");
        Box target = normalize(requested);
        Box[] out = start.clone();
        out[active] = target;
        for (int i = 0; i < out.length; i++) {
            if (i != active && overlaps(target, out[i])) out[i] = null;
        }
        // Dropping onto an equal-sized tile swaps their exact positions,
        // including two widgets side by side in the same row.
        for (int i = 0; i < out.length; i++) {
            if (out[i] != null) continue;
            Box b = start[i], old = start[active];
            if (target.equals(b) && b.w == old.w && b.h == old.h) {
                out[i] = old;
            } else {
                Box down = free(out, b, true);
                Box up = free(out, b, false);
                if (down.y + b.h > END && up.y < 0) return compact(start, active, target);
                out[i] = down.y + b.h > END || (up.y >= 0 && b.y - up.y < down.y - b.y)
                        ? up : down;
            }
        }
        return out;
    }

    // Rare case: gaps on both sides are too fragmented for a displaced tile.
    // Only one gap (shorter than a full widget row) can be skipped at the target.
    private static Box[] compact(Box[] start, int active, Box target) {
        Box[] out = new Box[start.length];
        out[active] = target;
        int y = 0;
        for (int i : byTop(start)) {
            if (i == active) continue;
            Box b = start[i];
            if (y < target.y + target.h + GAP && y + b.h + GAP > target.y)
                y = target.y + target.h + GAP;
            out[i] = b.at(y);
            y += b.h + GAP;
        }
        return out;
    }

    /** v1 binds the rectangle to a particular Android widget, not just its reusable slot. */
    static String encode(Box b, int id) {
        if (id <= 0 || b == null || !b.equals(normalize(b))) return null;
        return "1:" + id + ":" + b.x + ":" + b.y + ":" + b.w + ":" + b.h;
    }

    static Box decode(String text, int id) {
        if (id <= 0 || text == null || text.length() > 32) return null;
        String[] fields = text.split(":", -1);
        if (fields.length != 6) return null;
        try {
            Box b = new Box(Integer.parseInt(fields[2]), Integer.parseInt(fields[3]),
                    Integer.parseInt(fields[4]), Integer.parseInt(fields[5]));
            // Canonical equality rejects unknown versions, stale IDs, signs,
            // padding, non-ASCII digits and out-of-range or unsnapped rectangles.
            return text.equals(encode(b, id)) ? b : null;
        } catch (NumberFormatException invalid) {
            return null;
        }
    }
}
