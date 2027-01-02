package app.lawnchair.personal;

/**
 * One icon gesture's draft. Store widget dimensions in dp, independently of the
 * window chrome, and fractions of the travel remaining after it has been sized.
 */
public final class WidgetFrame {
    static final String PREFIX = "widget_frame:";
    private static final int SCALE = 10000;
    private final int id, minWidth, minHeight, naturalHeight;
    private final float density;
    private boolean fill;
    private int maxWidth, maxHeight, wantedWidth, wantedHeight, x, y;
    int left, top, width, height;

    WidgetFrame(int id, float density, int minWidth, int minHeight, int naturalHeight) {
        this.id = id;
        this.density = density;
        this.minWidth = minWidth;
        this.minHeight = minHeight;
        this.naturalHeight = naturalHeight;
        restore(null);
    }

    // 1:appWidgetId:widthDp:heightDp:x10000:y10000
    public static boolean valid(String value, int widgetId) {
        return parse(value, widgetId) != null;
    }

    private static int[] parse(String value, int id) {
        if (id <= 0 || value == null || value.length() > 36) return null;
        String[] fields = value.split(":", -1);
        if (fields.length != 6 || !"1".equals(fields[0])
                || !Integer.toString(id).equals(fields[1])) return null;
        int[] values = new int[4];
        for (int i = 0; i < values.length; i++) {
            String token = fields[i + 2];
            if (token.isEmpty() || token.length() > 5) return null;
            int number = 0;
            for (int p = 0; p < token.length(); p++) {
                int d = token.charAt(p) - '0';
                if (d < 0 || d > 9) return null;
                number = number * 10 + d;
            }
            if (number > SCALE || (i < 2 && number == 0)) return null;
            values[i] = number;
        }
        return values;
    }

    void restore(String value) {
        int[] saved = parse(value, id);
        wantedWidth = saved == null ? 0 : Math.round(saved[0] * density);
        wantedHeight = saved == null ? 0 : Math.round(saved[1] * density);
        x = saved == null ? SCALE / 2 : saved[2];
        y = saved == null ? SCALE / 2 : saved[3];
        fit(maxWidth, maxHeight);
    }

    String encode() {
        if (automatic()) return null;
        return "1:" + id + ":" + clamp(Math.round(wantedWidth / density), 1, SCALE)
                + ":" + clamp(Math.round(wantedHeight / density), 1, SCALE) + ":" + x + ":" + y;
    }

    boolean automatic() { return wantedWidth == 0; }

    private static int clamp(int v, int lo, int hi) { return Math.min(hi, Math.max(lo, v)); }

    void fillByDefault() { fill = true; }

    void fit(int availableWidth, int availableHeight) {
        maxWidth = Math.max(0, availableWidth);
        maxHeight = Math.max(0, availableHeight);
        int naturalWidth = fill ? maxWidth : Math.min(Math.round(maxWidth * .9f), Math.round(496 * density));
        width = clamp(automatic() ? naturalWidth : wantedWidth, minWidth, maxWidth);
        height = clamp(automatic() ? naturalHeight : wantedHeight, minHeight, maxHeight);
        left = Math.round((maxWidth - width) * (x / (float) SCALE));
        top = Math.round((maxHeight - height) * (y / (float) SCALE));
    }

    void moveTo(int l, int t) {
        int nextLeft = clamp(l, 0, maxWidth - width);
        int nextTop = clamp(t, 0, maxHeight - height);
        if (nextLeft == left && nextTop == top) return;
        if (automatic()) {
            wantedWidth = width;
            wantedHeight = height;
        }
        left = nextLeft;
        top = nextTop;
        position();
    }

    // Drag the physical lower-right corner. The opposite corner stays fixed.
    void resizeTo(int w, int h) {
        int nextWidth = clamp(w, minWidth, maxWidth - left);
        int nextHeight = clamp(h, minHeight, maxHeight - top);
        if (nextWidth == width && nextHeight == height) return;
        width = wantedWidth = nextWidth;
        height = wantedHeight = nextHeight;
        position();
    }

    private void position() {
        if (maxWidth > width) x = Math.round(left * (float) SCALE / (maxWidth - width));
        if (maxHeight > height) y = Math.round(top * (float) SCALE / (maxHeight - height));
    }

    // Keep the held icon reachable and the shortcut strip within a short slide.
    int holdLeft(int anchor, int cardWidth) {
        int edge = clamp(anchor, 0, maxWidth);
        int inset = Math.min(cardWidth / 2, Math.round(20 * density));
        int desired = automatic() ? edge - cardWidth / 2 : left - (cardWidth - width) / 2;
        return clamp(clamp(desired, edge - cardWidth + inset, edge - inset), 0, maxWidth - cardWidth);
    }

    int holdGap(boolean above) {
        if (automatic()) return 0;
        return Math.min(Math.round(44 * density), above ? maxHeight - height - top : top);
    }
}
