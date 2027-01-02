package app.lawnchair.personal;

/** Pick a legal footprint for a layout without changing the saved folder. */
final class FolderFit {
    final int width, height;
    final boolean fits, compatible;

    FolderFit(int kind, int currentWidth, int currentHeight, int apps, int mask) {
        int best = Integer.MAX_VALUE;
        boolean possible = false, space = false;
        int x = currentWidth, y = currentHeight;
        // Visited row-first: when both orientations work, offer landscape first.
        for (int h = 1; h <= 3; ++h) for (int w = 1; w <= 3; ++w) {
            if (!FolderPattern.compatible(kind, w, h, apps)) continue;
            possible = true;
            boolean available = (mask & FolderSizes.bit(w, h)) != 0;
            int score = Math.abs(w - currentWidth) + Math.abs(h - currentHeight);
            if (!available) score += 10;
            if (score >= best) continue;
            space = available;
            best = score;
            x = w;
            y = h;
        }
        width = x;
        height = y;
        compatible = possible;
        fits = space;
    }

    String label() { return width + " × " + height; }
}
