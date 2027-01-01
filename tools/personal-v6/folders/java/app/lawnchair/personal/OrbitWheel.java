package app.lawnchair.personal;

/**
 * The position is measured in spaces between icons, positive clockwise.
 * A physical view keeps its item until it crosses the gap just before 12 o'clock.
 */
final class OrbitWheel {
    private static final double TAU = 2 * Math.PI;
    private final int count;
    final int slots;
    final double spacing;
    private double position;
    private double lastX, lastY, startX, startY, velocity;
    private long lastTime;
    private boolean tracking, dragged, angleValid;

    OrbitWheel(int count) {
        if (count < 2) throw new IllegalArgumentException("Need at least two shortcuts");
        this.count = count;
        slots = Math.min(count, OrbitLayout.LIMIT);
        spacing = TAU / slots;
    }

    double position() { return position; }

    double angle(int view) { return (view + position) * spacing; }

    int item(int view) {
        if (count == slots) return view;
        int step = (int) Math.round(position);
        int slot = Math.floorMod(view + step, slots);
        return Math.floorMod(slot - step, count);
    }

    float opacity(int view) {
        if (count == slots) return 1;
        double at = view + position + .5;
        double distance = Math.abs(at - slots * Math.rint(at / slots));
        return (float) Math.min(1, distance / .33);
    }

    // Coordinates are measured from the actual clamped center of the ring.
    void begin(double x, double y, long time) {
        tracking = angleValid = true;
        dragged = false;
        startX = lastX = x;
        startY = lastY = y;
        velocity = 0;
        lastTime = time;
    }

    void move(double x, double y, long time, int slop, int radius) {
        if (!tracking) return;
        if (!dragged) {
            if (Math.hypot(x - startX, y - startY) <= slop) return;
            dragged = true;
        }
        // Do not infer a half-turn when a finger cuts across the center.
        boolean outside = Math.hypot(x, y) >= .45 * radius;
        double delta = Math.atan2(lastX * y - lastY * x, lastX * x + lastY * y);
        long dt = time - lastTime;
        if (!outside || !angleValid || Math.abs(delta) > Math.PI * .6) {
            velocity = 0;
        } else {
            position += delta / spacing;
            // Time-based smoothing handles batched motion and different refresh rates.
            if (dt > 0) {
                double speed = delta * 1000 / dt;
                if (dt >= 110) velocity = 0;
                else velocity += (speed - velocity) * (1 - Math.exp(-dt / 38.0));
            }
        }
        angleValid = outside;
        lastX = x;
        lastY = y;
        lastTime = time;
    }

    boolean dragged() { return dragged; }

    /** End the gesture, projecting a short, bounded coast in the release direction. */
    double release(boolean fling) {
        tracking = false;
        velocity = fling && dragged && Math.abs(velocity) >= 1.05
                ? Math.max(-20, Math.min(20, velocity)) : 0;
        return Math.round(position + velocity * .24 / spacing);
    }

    int duration(double target) {
        double arc = (target - position) * spacing;
        // The cubic ease-out has initial slope 3. Match the finger's speed
        // even when snapping the projected endpoint to the nearest icon.
        if (arc * velocity > 0 && Math.abs(arc) > spacing * .5) {
            return (int) Math.max(180, Math.min(780, 3000 * arc / velocity));
        }
        return (int) Math.min(250, 120 + 130 * Math.abs(arc));
    }

    void setPosition(double steps) {
        position = steps;
    }
}
