package app.lawnchair.personal;

/** Plain JVM tests. Run with DockShape.java, no Android mocks required. */
public final class DockShapeTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    private static void match(DockShape box, int l, int t, int r, int b, int top, int bottom) {
        check(box.left == l && box.top == t && box.right == r && box.bottom == b);
        check(box.topRadius == top && box.bottomRadius == bottom);
    }

    public static void main(String[] args) {
        DockShape attached = new DockShape(), floating = new DockShape();
        // Two rows with a 24dp gesture inset. The attached background fills
        // the bottom. The floating one has room around and below both rows.
        attached.update(1080, 510, 3, false, 24, 90, 0, 990, 400,
                0, 0, 0, 72, 0, 0, 0, 0);
        floating.update(1080, 510, 3, true, 24, 90, 0, 990, 400,
                0, 0, 0, 72, 0, 0, 0, 0);
        match(attached, 0, 0, 1080, 510, 72, 0);
        match(floating, 54, 12, 1026, 414, 72, 72);

        // Physical pixels stay additive on all four sides. A bottom margin
        // rounds the base of the attached dock.
        attached.update(1080, 510, 3, false, 24, 90, 0, 990, 400,
                0, 0, 0, 72, 25, 20, 40, 15);
        floating.update(1080, 510, 3, true, 24, 90, 0, 990, 400,
                0, 0, 0, 72, 25, 20, 40, 15);
        match(attached, 25, 20, 1040, 495, 72, 72);
        match(floating, 79, 32, 986, 399, 72, 72);

        for (int d = 1; d <= 4; d++) {
            // No space around the row, three-button navigation.
            floating.update(360*d, 120*d, d, true, 14, 0, 0, 360*d, 120*d,
                    0, 0, 0, 48*d, 0, 0, 0, 0);
            match(floating, 12*d, 4*d, 348*d, 64*d, 14*d, 14*d);
            // Icon row has extra space underneath. Leave 8dp below it.
            floating.update(360*d, 120*d, d, true, 0, 10*d, 0, 350*d, 60*d,
                    0, 0, 0, 24*d, 0, 0, 0, 0);
            match(floating, 12*d, 4*d, 348*d, 68*d, 0, 0);

            // All 0–100px slider steps, both side rails, a short single
            // row and tablet width. Even saturated values preserve the
            // visual difference and a positive area outside the system UI.
            for (int[] profile : new int[][] {
                    {72, 360, 0, 24, 24, 0}, {96, 400, 48, 24, 0, 0},
                    {320, 60, 0, 0, 0, 24}, {360, 96, 0, 0, 0, 0},
                    {900, 180, 0, 0, 0, 48} }) {
                int w = profile[0]*d, h = profile[1]*d;
                int l = profile[2]*d, t = profile[3]*d, r = profile[4]*d, b = profile[5]*d;
                for (int x = 0; x <= 100; x += 5) {
                    for (int y = 0; y <= 100; y += 5) {
                        attached.update(w, h, d, false, 100, 0, 0, w, h,
                                l, t, r, b, x, y, x, y);
                        floating.update(w, h, d, true, 100, 0, 0, w, h,
                                l, t, r, b, x, y, x, y);
                        check(floating.left > l && floating.top > t);
                        check(floating.right < w - r && floating.bottom < h - b);
                        float fw = floating.right - floating.left, fh = floating.bottom - floating.top;
                        check(fw > 0 && fh > 0);
                        check(fw <= attached.right - attached.left - 6*d);
                        check(fh <= attached.bottom - attached.top - 6*d);
                        check(2 * floating.topRadius <= Math.min(fw, fh));
                        check(floating.bottomRadius == floating.topRadius);
                        check((attached.bottomRadius == 0) == (y == 0));
                    }
                }
            }
        }
        System.out.println("Dock geometry OK");
    }
}
