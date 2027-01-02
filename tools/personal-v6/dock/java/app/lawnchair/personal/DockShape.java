package app.lawnchair.personal;

/** Hotseat-local geometry in pixels. This rectangle only bounds the background. */
final class DockShape {
    float left, top, right, bottom, topRadius, bottomRadius;

    void update(int width, int height, float density, boolean floating, float cornerDp,
                int contentLeft, int contentTop, int contentRight, int contentBottom,
                int safeLeft, int safeTop, int safeRight, int safeBottom,
                int insetLeft, int insetTop, int insetRight, int insetBottom) {
        left = top = 0;
        right = width;
        bottom = height;
        if (floating) {
            // Reserve the actual system bars first, even if icons or the
            // search row occupy the entire view. The gap is additional.
            right -= Math.min(width - 1, Math.max(0, safeRight));
            bottom -= Math.min(height - 1, Math.max(0, safeBottom));
            left = Math.min(right - 1, Math.max(0, safeLeft));
            top = Math.min(bottom - 1, Math.max(0, safeTop));
            float w = right - left, h = bottom - top;
            boolean rows = contentRight > contentLeft && contentBottom > contentTop;
            float side = (width < height ? 6f : 12f) * density;
            left += gap(w, rows ? contentLeft - left : 0, side, 12 * density);
            right -= gap(w, rows ? right - contentRight : 0, side, 12 * density);
            top += gap(h, rows ? contentTop - top : 0, 4 * density, 8 * density);
            bottom -= gap(h, rows ? bottom - contentBottom : 0, 8 * density, 8 * density);
        }

        // Native sliders are in physical px. Preserve at least half of
        // each style's own span, even when opposing insets would cross.
        float l = Math.max(0, insetLeft), r = Math.max(0, insetRight);
        float t = Math.max(0, insetTop), b = Math.max(0, insetBottom);
        float x = factor(right - left, l + r);
        float y = factor(bottom - top, t + b);
        left += x * l;
        right -= x * r;
        top += y * t;
        bottom -= y * b;

        boolean roundBase = floating || bottom < height;
        float radius = Float.isFinite(cornerDp) ? Math.max(0f, cornerDp * density) : 0f;
        topRadius = Math.min(radius, Math.min((right - left) * .5f,
                (bottom - top) * (roundBase ? .5f : 1f)));
        bottomRadius = roundBase ? topRadius : 0f;
    }

    /** Only the ink is inset. Each action keeps its full 48dp touch target. */
    static float shortcutRadius(float density, int width, int height) {
        return Math.min(20f * density, Math.min(width, height) * .5f);
    }

    /** Fit the outer surface to the second row of a stacked phone hotseat.
     * Edges are local coordinates, including the offset of any side cutout.
     * Never pull an attached panel away from the bottom of the display. */
    void fitShortcuts(float density, int safeLeft, int safeRightEdge, int safeBottomEdge,
                      int barLeft, int barTop, int barRight, int barBottom) {
        if (barLeft >= barRight || barTop >= barBottom) return;
        float r = shortcutRadius(density, barRight - barLeft, barBottom - barTop);
        float middle = (barTop + barBottom) * .5f;
        float inkBottom = middle + r;
        float below = Math.max(0, safeBottomEdge - inkBottom);
        // Divide scarce room between inner padding and a visible outside gap.
        // Larger margins (Island) still lift the whole dock above navigation.
        bottom = Math.max(bottom, inkBottom + Math.min(6f * density, below * .5f));
        left = Math.min(left, Math.max(safeLeft, barLeft - 4f * density));
        right = Math.max(right, Math.min(safeRightEdge, barRight + 4f * density));
        top = Math.min(top, Math.max(0, middle - r - 4f * density));

        // For nested circular ends, the limiting corner is the one with least
        // space on either side. At internal tangency:
        // (R-r-dx)^2 + (R-r-dy)^2 = (R-r)^2. Reserve a thin border first.
        // This prevents large Capsule radii cutting across a short inner pill,
        // including on docks with several icon rows.
        float side = Math.max(0, Math.min(barLeft - left, right - barRight));
        float lower = Math.max(0, bottom - inkBottom);
        float border = Math.min(2f * density, Math.min(side, lower));
        float dx = side - border, dy = lower - border;
        float limit = r + border + dx + dy + (float) Math.sqrt(2f * dx * dy);
        if (bottomRadius > 0) {
            // Match the two ends and keep the first row rounded even when
            // multiple rows give the background a much greater height.
            topRadius = bottomRadius = Math.min(Math.min(topRadius, limit), 48f * density);
        } else {
            topRadius = Math.min(topRadius, 48f * density);
        }
    }

    private static float gap(float span, float room, float minimum, float padding) {
        return Math.min(span * .4f, Math.max(minimum, room - padding));
    }

    private static float factor(float size, float totalInset) {
        return totalInset * 2 > size ? size * .5f / totalInset : 1f;
    }
}
