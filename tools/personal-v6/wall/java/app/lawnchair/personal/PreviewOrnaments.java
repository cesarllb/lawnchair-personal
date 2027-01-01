package app.lawnchair.personal;

import android.content.Context;
import android.graphics.Canvas;

import java.lang.ref.WeakReference;
import java.util.List;

import app.lawnchair.studio.Decor;
import app.lawnchair.studio.DecorRenderer;
import app.lawnchair.studio.Design;
import app.lawnchair.studio.Motion;
import app.lawnchair.studio.Scene;
import app.lawnchair.studio.StudioStore;
import app.lawnchair.studio.Target;

/** The live preview, thumbnails and export can render on different threads.
 * Keep just indices and decoded styles for the current immutable scene on each. */
public final class PreviewOrnaments {
    private static final ThreadLocal<PreviewOrnaments> LAST = new ThreadLocal<>();
    private static volatile Object revision = new Object();

    private final Object version;
    private final WeakReference<Scene> source;
    private final int[] indices;
    private final Decor[] styles;
    private int count;

    private PreviewOrnaments(Context context, Scene scene, Object stamp) {
        source = new WeakReference<>(scene);
        version = stamp;
        List<Target> items = scene.getTargets();
        indices = new int[items.size()];
        styles = new Decor[indices.length];
        for (int i = 0; i < indices.length; i++) {
            Target item = items.get(i);
            Decor decor = StudioStore.INSTANCE.decor(context, item.getId(), item.getKind());
            if (decor == null) continue;
            indices[count] = i;
            styles[count++] = decor;
        }
    }

    public static void invalidate() {
        revision = new Object();
    }

    public static void draw(Canvas canvas, Context context, Scene scene, Design design, float time) {
        Object stamp = revision;
        PreviewOrnaments cache = LAST.get();
        if (cache == null || cache.version != stamp || cache.source.get() != scene) {
            cache = new PreviewOrnaments(context, scene, stamp);
            LAST.set(cache);
        }
        if (design.getMotion() == Motion.STATIC) time = 0;
        for (int i = 0; i < cache.count; i++) {
            DecorRenderer.INSTANCE.draw(canvas, scene.getTargets().get(cache.indices[i]), cache.styles[i], time);
        }
    }
}
