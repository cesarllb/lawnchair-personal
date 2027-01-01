package app.lawnchair.personal;

/** Persist one layout on the folder, independently of its opening gesture.
 * Leave the preexisting launcher and One UI bits untouched. */
final class FolderPattern {
    static final int CLASSIC = 0, ONE_UI = 0x20, HERO = 0x400, CIRCLE = 0x800,
            TRIANGLE = 0x1000, CAPSULE = 0x2000;
    static final int[] CHOICES = {CLASSIC, ONE_UI, HERO, CIRCLE, TRIANGLE, CAPSULE};

    static boolean compatible(int kind, int w, int h, int apps) {
        if (kind == CLASSIC) return true;
        if (kind == ONE_UI) return w == 2 && h == 2;
        if (w < 1 || w > 3 || h < 1 || h > 3 || apps < 2) return false;
        switch (kind) {
            case HERO: return w >= 2 && h >= 2;
            case CIRCLE:
            case TRIANGLE: return apps >= 3 && w == h && w >= 2;
            case CAPSULE: return (w == 1) != (h == 1);
            default: return false;
        }
    }

    static boolean trio(int kind) { return kind == CIRCLE || kind == TRIANGLE; }

    private FolderPattern() {}
}
