package app.lawnchair.personal;

/** A shortcut owns a panel independently of its position on the bar or its widget IDs. */
final class DockPopupFrame {
    final String key;
    final WidgetFrame frame;
    final boolean widgets;
    private final float density;
    private int maxW, maxH;

    DockPopupFrame(boolean widgets, int slot, float density) {
        this.widgets = widgets;
        this.density = density;
        key = (widgets ? "dock_popup:widgets:" : "dock_popup:controls:") + slot;
        // Reuse the dp + fractional travel format. Zero is reserved by WidgetFrame.
        frame = new WidgetFrame(slot + 1, density, dp(240), dp(200), dp(200));
    }

    private int dp(int amount) { return Math.round(amount * density); }

    void restore(String value) {
        frame.restore(value);
    }


    void fit(int width, int height) {
        maxW = Math.max(0, width);
        maxH = Math.max(0, height);
        frame.fit(maxW, maxH);
    }

    int naturalWidth() {
        return widgets ? Math.min(maxW, dp(560)) : Math.min(maxW,
                Math.min(dp(416), Math.max(dp(240), maxW - dp(24))));
    }

    // Apply only after measuring the content. Its natural height can change when
    // controls arrive asynchronously, or when a widget is added or removed.
    void wrap(int height) {
        frame.width = naturalWidth();
        frame.height = Math.min(maxH, Math.max(0, height));
        frame.left = (maxW - frame.width) / 2;
        frame.top = widgets ? maxH - frame.height : (maxH - frame.height) / 2;
    }
}
