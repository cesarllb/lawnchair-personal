package app.lawnchair.personal;

/** Physical edges, independent of text direction. Position is a fraction of the unused length. */
final class SliderBounds {
    final int left, top, right, bottom;

    private SliderBounds(int l, int t, int r, int b) {
        left = l;
        top = t;
        right = r;
        bottom = b;
    }

    static SliderBounds place(int edge, int length, int position,
            int left, int top, int right, int bottom, int thickness, int minSpan) {
        if (thickness <= 0 || right - left < thickness || bottom - top < thickness) return null;
        boolean vertical = edge == SliderConfig.LEFT || edge == SliderConfig.RIGHT;
        int available = vertical ? bottom - top : right - left;
        int span = Math.min(available, Math.max(minSpan, Math.round(available * length / 100f)));
        int offset = Math.round((available - span) * position / 100f);
        int x = vertical ? (edge == SliderConfig.LEFT ? left : right - thickness) : left + offset;
        int y = vertical ? top + offset : (edge == SliderConfig.TOP ? top : bottom - thickness);
        return new SliderBounds(x, y, x + (vertical ? thickness : span), y + (vertical ? span : thickness));
    }
}
