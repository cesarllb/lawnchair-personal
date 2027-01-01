package app.lawnchair.personal;

/** Each cell in the mask is a legal footprint, row-major from 1x1 through 3x3. */
final class FolderSizes {
    private final int mask;
    FolderSizes(int mask) { this.mask = mask; }

    static int bit(int w, int h) {
        return w >= 1 && w <= 3 && h >= 1 && h <= 3 ? 1 << ((h - 1) * 3 + w - 1) : 0;
    }

    // Keep the other axis whenever possible. Disconnected groups of legal
    // footprints must still be reachable from either control.
    int companion(boolean width, int choice, int current) {
        int best = 0;
        for (int i = 1; i <= 3; i++) {
            int candidate = width ? bit(choice, i) : bit(i, choice);
            if ((mask & candidate) == 0) continue;
            if (best == 0 || Math.abs(i - current) < Math.abs(best - current)) best = i;
        }
        return best;
    }
}
