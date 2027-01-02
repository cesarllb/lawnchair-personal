package app.lawnchair.personal;

import app.lawnchair.studio.Art;
import app.lawnchair.studio.Design;
import app.lawnchair.studio.Motion;

/** All edits produce an ordinary LC1-compatible Studio draft. */
final class StudioTuning {
    static final int DENSITY = 0, SIZE = 1, OPACITY = 2, MOVEMENT = 3;
    static final int[] COLORS = {0xfff391a5, 0xffffac55, 0xffecd96f, 0xff87ddb6,
            0xff61ceda, 0xff758afa, 0xffba8af4};

    static boolean depth(Art art) { return art == Art.SPLATS || art == Art.ORBIT; }

    static int parse(String raw) {
        String hex = raw.trim();
        if (hex.startsWith("#")) hex = hex.substring(1);
        if (hex.length() != 6) return 0;
        int value = 0;
        for (int i = 0; i < 6; i++) {
            int digit = Character.digit(hex.charAt(i), 16);
            if (digit < 0) return 0;
            value = (value << 4) | digit;
        }
        return value | 0xff000000;
    }

    static Design defaults(Design d) {
        if (d.getArt() == Art.FLOW) {
            for (FlowCollection item : FlowCollection.ALL)
                if (item.design.getSeed() == d.getSeed()) return item.design;
        }
        return new Design(d.getArt(), d.getSeed(), 0, 55, 50, 50,
                depth(d.getArt()) ? Motion.DYNAMIC : Motion.INTERACTIVE, true, 85);
    }

    static Design amount(Design d, int parameter, int value) {
        int amount = Math.min(100, Math.max(0, value));
        return new Design(d.getArt(), d.getSeed(), d.getColor(),
                parameter == DENSITY ? amount : d.getDensity(),
                parameter == SIZE ? amount : d.getShape(),
                parameter == MOVEMENT ? amount : d.getMovement(),
                d.getMotion(), d.getGradient(), parameter == OPACITY ? amount : d.getOpacity());
    }

    static Design style(Design d, int color, boolean gradient, Motion mode) {
        // A still preset can start with zero movement. Only supply an initial
        // amount when explicitly switching from still to an animated mode.
        int amount = mode != Motion.STATIC && d.getMotion() == Motion.STATIC && d.getMovement() == 0
                ? 50 : d.getMovement();
        return new Design(d.getArt(), d.getSeed(), color, d.getDensity(), d.getShape(),
                amount, mode, gradient, d.getOpacity());
    }
}
