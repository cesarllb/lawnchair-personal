package app.lawnchair.personal;

/** A single persisted layout. Keep the original layout and circular-opening bits. */
final class FolderPattern {
    static final int CLASSIC = 0, ONE_UI = 0x20, RADIAL = 0x40,
            HERO = 0x400, CIRCLE = 0x800, TRIANGLE = 0x1000, CAPSULE = 0x2000,
            HONEYCOMB = 0x4000, HEART = 0x8000, ARC = 0x10000, DIAMOND = 0x20000,
            FEATURE = 0x40000, STACK = 0x80000;
    static final int[] CHOICES = {ONE_UI, RADIAL, HONEYCOMB, HEART, ARC, DIAMOND,
            FEATURE, STACK, HERO, CIRCLE, TRIANGLE, CAPSULE, CLASSIC};

    static boolean compatible(int kind, int w, int h, int apps) {
        if (kind == CLASSIC) return true;
        if (kind == ONE_UI) return w == h && (w == 2 || w == 3);
        if (w < 1 || w > 3 || h < 1 || h > 3 || apps < 2) return false;
        switch (kind) {
            case HERO: return w >= 2 && h >= 2;
            case CIRCLE:
            case TRIANGLE: return apps >= 3 && w == h && w >= 2;
            case CAPSULE: return (w == 1) != (h == 1);
            case ARC:
            case STACK: return w >= 2 && (h == 1 || w == h);
            case RADIAL:
            case HONEYCOMB:
            case HEART:
            case DIAMOND:
            case FEATURE: return w == h && w >= 2;
            default: return false;
        }
    }

    static int capacity(int kind, int w, int h) {
        switch (kind) {
            case ONE_UI: return 9;
            case RADIAL: return 7;
            case HONEYCOMB: return 6;
            case HERO:
            case HEART:
            case ARC: return 5;
            case DIAMOND:
            case FEATURE: return 4;
            case CAPSULE: return Math.max(w, h) + 1;
            default: return 3;
        }
    }

    static boolean trio(int kind) { return kind == CIRCLE || kind == TRIANGLE; }

    // Radius of both end caps and rise of the arch's centerline, in plate pixels.
    // Keep the band equally thick at the crown and feet even on a 3 × 1 plate.
    static float archRadius(float w, float h) { return Math.min(.17f * w, .247f * h); }

    static float archRise(float w, float h) {
        return Math.min(.39f * w, .96f * h - 2 * archRadius(w, h));
    }

    private FolderPattern() {}
}
