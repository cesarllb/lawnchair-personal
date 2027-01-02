package app.lawnchair.personal;

/** Pure JVM checks for the shortcut widget sheet's downward drag. */
public final class WidgetPullTest {
    private static final float X = 127.5f, Y = 363.25f;
    private static int releases;

    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    private static void distance(WidgetPull pull, float expected) {
        check(Math.abs(pull.distance() - expected) < .001f,
                "distance " + pull.distance() + ", expected " + expected);
    }

    private static void idle(WidgetPull pull) {
        distance(pull, 0);
        check(!pull.move(X, Y + 900), "move without a new DOWN");
        check(!pull.finish(9000, 180), "release without a new DOWN");
        distance(pull, 0);
    }

    private static void directions() {
        WidgetPull pull = new WidgetPull(8, 2);
        idle(pull);
        pull.begin(X, Y, false);
        check(!pull.move(X, Y + 500), "blocked start");
        idle(pull);
        pull.begin(X, Y, true);
        check(!pull.finish(5000, 100), "fling without movement");

        for (int sign : new int[]{-1, 1}) {
            pull.begin(X, Y, true);
            check(!pull.move(X + sign * 4, Y - 6), "small initial wobble");
            check(!pull.move(X, Y + 8), "slop is exclusive");
            distance(pull, 0);
            check(pull.move(X, Y + 8.25f), "vertical capture");
            distance(pull, .25f);
            check(!pull.finish(9000, 1000), "too short even at high velocity");

            pull.begin(X, Y, true);
            check(!pull.move(X + sign * 20, Y + 2), "horizontal paging");
            check(!pull.move(X, Y + 700), "horizontal swipe must stay disarmed");
            idle(pull);

            pull.begin(X, Y, true);
            check(!pull.move(X + sign * 12, Y + 15), "1.25 direction boundary");
            check(!pull.finish(9999, 20), "direction boundary did not capture");
            pull.begin(X, Y, true);
            check(pull.move(X + sign * 12, Y + 15.25f), "downward diagonal");
            distance(pull, 7.25f);
            pull.reset();
            idle(pull);
        }

        pull.begin(X, Y, true);
        check(!pull.move(X, Y - 9), "upward scrolling");
        check(!pull.move(X, Y + 600), "upward swipe must stay disarmed");
        idle(pull);
    }

    private static void reversalAndCancel() {
        WidgetPull pull = new WidgetPull(11, 1);
        pull.begin(X, Y, true);
        check(pull.move(X, Y + 300), "long drag");
        distance(pull, 289);
        check(pull.move(X + 400, Y + 24), "keep capture on sideways reversal");
        distance(pull, 13);
        check(pull.move(X, Y - 15), "keep capture above origin");
        distance(pull, 0);
        check(!pull.finish(4000, 280), "reversed pull must use current distance");
        idle(pull);
        pull.begin(X, Y, true);
        check(pull.move(X, Y + 80) && pull.move(X, Y + 2), "return to slop");
        distance(pull, 0);
        check(pull.move(X, Y + 131) && pull.finish(0, 1200), "drag down again");
        idle(pull);

        pull.begin(X, Y, true);
        check(pull.move(X, Y + 300), "capture before cancellation");
        pull.reset();
        pull.reset();
        idle(pull);
        pull.begin(X, Y, true);
        check(pull.move(X, Y + 300), "capture before replacement DOWN");
        pull.begin(10, 30, false);
        idle(pull);
        pull.begin(10, 30, true);
        check(pull.move(10, 72), "fresh origin after blocked gesture");
        distance(pull, 31);
        check(!pull.finish(0, 200), "no distance inherited from previous gesture");
    }

    private static void release(float density, int height, float pixels, float velocity, boolean dismiss) {
        // Touch slop is already in px. Distance and velocity constants are specified in dp.
        int slop = 13;
        WidgetPull pull = new WidgetPull(slop, density);
        pull.begin(X, Y, true);
        check(pull.move(X, Y + slop + pixels), "capture before release");
        distance(pull, pixels);
        check(pull.finish(velocity, height) == dismiss, "density=" + density + " height=" + height
                + " px=" + pixels + " velocity=" + velocity + " expected dismissal=" + dismiss);
        idle(pull);
        releases++;
    }

    public static void main(String[] args) {
        directions();
        reversalAndCancel();
        for (float density : new float[]{.75f, 1, 1.5f, 2, 2.625f, 3, 4}) {
            float fast = 900 * density, minimum = 24 * density;
            for (int height : new int[]{120, 357, 480, 900, 1920, 3000}) {
                float threshold = Math.min(120 * density, height * .25f);
                release(density, height, threshold - .25f, 0, false);
                release(density, height, threshold, 0, true);
                release(density, height, threshold + 100, -fast, false);
                release(density, height, threshold + 100, -fast - 1, false);
                release(density, height, threshold + 100, -fast + 1, true);
                if (minimum < threshold) {
                    release(density, height, minimum - .25f, fast * 2, false);
                    release(density, height, minimum, fast - 1, false);
                    release(density, height, minimum, fast, true);
                    release(density, height, minimum, fast + 1, true);
                }
            }
        }
        System.out.println("Widget pull: capture, cancellation, reversal and " + releases + " releases OK");
    }
}
