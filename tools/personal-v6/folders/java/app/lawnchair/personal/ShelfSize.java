package app.lawnchair.personal;

/** All lengths are pixels. The app grid and footer have already claimed their space. */
final class ShelfSize {
    private ShelfSize() {}

    static int reserve(int available, int desired, int header, boolean collapsed) {
        if (available < header) return 0;
        return collapsed ? header : Math.min(available, Math.max(desired, header));
    }

    // Render at the smallest size the provider supports. Use a single scale
    // for both axes and let the other axis fill the shelf when possible.
    static float scale(int w, int h, int minW, int minH) {
        if (w <= 0 || h <= 0) return 1f;
        return Math.min(w / (float) Math.max(w, minW), h / (float) Math.max(h, minH));
    }

    static int minimum(int preferred, int resizable, boolean canResize, int padding, int limit) {
        int size = canResize && resizable > 0 ? Math.min(preferred, resizable) : preferred;
        return (int) Math.min(limit, (long)Math.max(0, size) + padding);
    }
}
