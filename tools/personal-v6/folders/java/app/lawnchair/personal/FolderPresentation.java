package app.lawnchair.personal;

import static app.lawnchair.personal.FolderPattern.*;
import android.content.Context;
import com.android.launcher3.model.data.FolderInfo;

/** Upper bits in FolderInfo.options. Zero preserves the native popup and paging. */
public final class FolderPresentation {
    // Persisted ordinals, independent of the order in the editor. Append only.
    private static final int[] SHAPES = {CLASSIC, ONE_UI, RADIAL, HONEYCOMB, HEART,
            ARC, DIAMOND, FEATURE, STACK, HERO, CIRCLE, TRIANGLE, CAPSULE};
    static final int CONTEXTUAL = 1 << 24, CONTINUOUS = 1 << 25;
    static final int MASK = 0xff << 20;
    static final int FADE = 1, RISE = 2;

    private FolderPresentation() {}

    static int shape(FolderInfo info) {
        int code = (info.options >>> 20) & 15;
        return code < SHAPES.length ? SHAPES[code] : CLASSIC;
    }

    static int entrance(FolderInfo info) {
        int motion = (info.options >>> 26) & 3;
        return motion <= RISE ? motion : 0;
    }

    public static boolean contextual(FolderInfo info) {
        return info != null && info.hasOption(CONTEXTUAL);
    }

    public static boolean continuous(Context context, FolderInfo info) {
        return info != null && info.hasOption(CONTINUOUS);
    }

    static int encode(int shape, int motion, boolean contextual, boolean continuous) {
        int code = 0;
        for (int i = 1; i < SHAPES.length; ++i) if (SHAPES[i] == shape) code = i;
        return (code << 20) | (motion << 26) | (contextual ? CONTEXTUAL : 0)
                | (continuous ? CONTINUOUS : 0);
    }

    static int width(int shape) { return shape == ARC || shape == CAPSULE ? 3 : 2; }
    static int height(int shape) { return width(shape) == 3 ? 1 : 2; }
    static float aspect(int shape) { return shape == ARC ? 1.55f : shape == CAPSULE ? 3f : 1f; }
}
