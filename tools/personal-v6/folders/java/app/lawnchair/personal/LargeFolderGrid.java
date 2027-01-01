package app.lawnchair.personal;

/** Fixed positions for the native 2x2 folder's direct actions and overflow tile. */
public final class LargeFolderGrid {
    private final int remaining;

    public LargeFolderGrid(int remaining) {
        this.remaining = Math.max(0, remaining);
    }

    public int slotCount() {
        return Math.min(9, remaining);
    }

    public float centerX(int slot, boolean rtl) {
        int column = slot % 3;
        return ((rtl ? 2 - column : column) + .5f) / 3;
    }

    public float centerY(int slot) {
        return (slot / 3 + .5f) / 3;
    }

    public float iconSize(float width, float height) {
        return Math.max(0f, Math.min(width, height)) * (.83f / 3);
    }

    public int indexAt(float x, float y, boolean rtl) {
        // The entire cell belongs to its icon. The overflow group, empty
        // slots and outer padding open the folder through the normal path.
        if (!(x >= 0 && x < 1 && y >= 0 && y < 1)) return -1;
        int column = (int) (x * 3);
        int slot = (int) (y * 3) * 3 + (rtl ? 2 - column : column);
        return slot < (remaining > 9 ? 8 : remaining) ? slot : -1;
    }
}
