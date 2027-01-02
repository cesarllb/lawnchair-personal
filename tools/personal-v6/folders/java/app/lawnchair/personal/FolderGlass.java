package app.lawnchair.personal;

/** Match the native surface override in the editor. */
final class FolderGlass {
    private FolderGlass() {}

    static int tint(int base, int opacity) {
        return (base & 0xffffff) | ((Math.max(0, Math.min(100, opacity)) * 255 / 100) << 24);
    }
}
