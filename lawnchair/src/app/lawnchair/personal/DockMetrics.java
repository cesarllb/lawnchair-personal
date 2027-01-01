package app.lawnchair.personal;

/** Pixel dimensions for the stacked phone dock. Inline and side rails use their native profile. */
public final class DockMetrics {
    private DockMetrics() {}

    public static int row(int icon, int label, boolean labels, int touch) {
        // ShortcutAndWidgetContainer centres the icon, then lays the label below it.
        // 8dp per edge also leaves room when the pager takes 8dp out of the row.
        int padding = Math.round(touch / 6f);
        int below = labels ? Math.max(0, label) : 0;
        return Math.max(touch, icon + 2 * (padding + below));
    }

    public static int height(int row, int count, int bottom, int search, int touch) {
        int gap = search > 0 ? Math.round(touch / 12f) : 0;
        return row * count + bottom + search + gap;
    }
}
