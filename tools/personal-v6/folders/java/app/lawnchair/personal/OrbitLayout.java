package app.lawnchair.personal;

/** Bounds in window pixels. Index count is the full-folder button. */
final class OrbitLayout {
    static final int LIMIT = 8;
    final int[] left, top;
    final int size, extent;

    private OrbitLayout(int n, float density, int width, int height, int x, int y, int side) {
        size = side;
        left = new int[n + 1];
        top = new int[n + 1];
        // The worst case for eight square targets is a diagonal neighbour at 45 degrees.
        int radius = (int) Math.ceil((side + 2 * density) * (n > 4 ? 1.5 : 1.22));
        extent = radius + (side + 1) / 2 + Math.round(9 * density);
        left[n] = Math.max(extent, Math.min(width - extent, x)) - side / 2;
        top[n] = Math.max(extent, Math.min(height - extent, y)) - side / 2;
        for (int i = 0; i < n; i++) {
            double angle = Math.PI * 2 * i / n;
            left[i] = left[n] + (int) Math.round(radius * Math.sin(angle));
            top[i] = top[n] - (int) Math.round(radius * Math.cos(angle));
        }
    }

    static OrbitLayout fit(int n, float density, int width, int height, int x, int y) {
        if (n < 2 || n > LIMIT) return null;
        for (int dp = 60; dp >= 48; dp -= 4) {
            OrbitLayout ring = new OrbitLayout(n, density, width, height, x, y, Math.round(dp * density));
            if (2 * ring.extent <= Math.min(width, height)) return ring;
        }
        return null;
    }
}
