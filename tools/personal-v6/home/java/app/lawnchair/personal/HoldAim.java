package app.lawnchair.personal;

/** Direction is chosen once per hold. Aiming across the row must never start an icon drag. */
final class HoldAim {
    private final boolean above;
    private boolean aiming;
    private int selected = -1;

    HoldAim(boolean above) { this.above = above; }

    boolean move(float dx, float dy, int slop, int hit) {
        if (!aiming) {
            float toward = above ? -dy : dy;
            // Allow diagonal travel from the two outer icons of the dock.
            if (toward >= slop && (hit >= 0 || toward * 5 >= Math.abs(dx))) aiming = true;
            else if (toward < -slop || Math.abs(dx) > 2 * slop) return false;
        }
        selected = aiming ? hit : -1;
        return true;
    }

    int selected() { return selected; }

    // Never arm on UP: a shortcut may have loaded underneath a stationary finger.
    boolean release(int hit) { return hit >= 0 && hit == selected; }
}
