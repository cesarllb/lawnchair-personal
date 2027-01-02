package app.lawnchair.personal;

/** One finger, one direction decision. An ordinary scroll stays a scroll at the top. */
final class WidgetPull {
    private final int slop;
    private final float density;
    private float startX, startY, offset;
    private boolean pending, dragging;

    WidgetPull(int slop, float density) {
        this.slop = slop;
        this.density = density;
    }

    void begin(float x, float y, boolean allowed) {
        reset();
        pending = allowed;
        startX = x;
        startY = y;
    }

    boolean move(float x, float y) {
        float dy = y - startY;
        if (pending) {
            float dx = Math.abs(x - startX);
            if (Math.max(dx, Math.abs(dy)) <= slop) return false;
            pending = false;
            dragging = dy > slop && dy > 1.25f * dx;
        }
        if (dragging) offset = Math.max(0, dy - slop);
        return dragging;
    }

    float distance() { return offset; }

    boolean finish(float velocityY, int height) {
        float fast = 900 * density;
        boolean dismiss = dragging && height > 0 && velocityY > -fast &&
                (offset >= Math.min(120 * density, height * .25f)
                        || (offset >= 24 * density && velocityY >= fast));
        reset();
        return dismiss;
    }

    void reset() {
        pending = dragging = false;
        offset = 0;
    }
}
