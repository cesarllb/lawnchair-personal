package app.lawnchair.personal;

import app.lawnchair.studio.Art;
import app.lawnchair.studio.Design;
import app.lawnchair.studio.Motion;

/** All style information stays in Design, including for LC1 sharing and saved styles. */
final class FlowCollection {
    // The original three use the exact seeds and parameters from Personal 7.3.
    // Reserved seeds keep new silhouettes when changing color, scale or movement.
    static final int AURORA = 0x4c430101, DUNAS = 0x4c430102, BRUMA = 0x4c430103,
            CORAL = 0x4c430104, LAGO = 0x4c430105, SEDA = 0x4c430106;
    static final FlowCollection[] ALL = {
        new FlowCollection("Marea", 42, 0xff42abd7, 31, 65, 38, Motion.INTERACTIVE, 66),
        new FlowCollection("Ocaso", 15, 0xffed785b, 16, 88, 0, Motion.STATIC, 74),
        new FlowCollection("Iris", 6, 0xff9381fa, 74, 63, 23, Motion.DYNAMIC, 75),
        new FlowCollection("Aurora", AURORA, 0xff41d9aa, 63, 84, 31, Motion.DYNAMIC, 82),
        new FlowCollection("Dunas", DUNAS, 0xfff4ab52, 36, 62, 25, Motion.INTERACTIVE, 88),
        new FlowCollection("Bruma", BRUMA, 0xff8bbafe, 84, 29, 17, Motion.DYNAMIC, 61),
        new FlowCollection("Coral", CORAL, 0xfff43e73, 49, 64, 35, Motion.INTERACTIVE, 81),
        new FlowCollection("Lago", LAGO, 0xff219598, 95, 36, 18, Motion.INTERACTIVE, 70),
        new FlowCollection("Seda", SEDA, 0xffbd73e4, 33, 77, 25, Motion.DYNAMIC, 80)
    };

    final String name;
    final Design design;

    private FlowCollection(String name, int seed, int color, int density, int size, int amount,
            Motion motion, int opacity) {
        this.name = name;
        this.design = new Design(Art.FLOW, seed, color, density, size, amount, motion, true, opacity);
    }

    /** Seed identifies the composition. Tuning its colors or motion does not change its name. */
    static int selected(Design current) {
        if (current == null || current.getArt() != Art.FLOW) return -1;
        for (int i = 0; i < ALL.length; i++) {
            if (ALL[i].design.getSeed() == current.getSeed()) return i;
        }
        return -1;
    }

    static String nameOf(Design current) {
        int index = selected(current);
        return index < 0 ? null : ALL[index].name;
    }

    /** The native Flow pattern action changes only the art, unlike picking a preset. */
    static Design withSettings(Design current) {
        if (current.getArt() == Art.FLOW) return current;
        return new Design(Art.FLOW, current.getSeed(), current.getColor(), current.getDensity(),
                current.getShape(), current.getMovement(), current.getMotion(), current.getGradient(),
                current.getOpacity());
    }
}
