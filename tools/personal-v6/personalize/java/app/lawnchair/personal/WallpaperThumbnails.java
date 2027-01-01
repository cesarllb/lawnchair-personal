package app.lawnchair.personal;

import android.graphics.Bitmap;
import android.util.Log;
import app.lawnchair.ui.popup.WallpaperScene;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.atomic.AtomicBoolean;
import kotlin.Pair;

/** Process cache for Personalize's five built-in illustrations (1,024,000 bytes).
 * Never retain a screen, a user photo, or a full-resolution wallpaper here. */
public final class WallpaperThumbnails {
    private static final AtomicBoolean scheduled = new AtomicBoolean();
    private static volatile List<Pair<WallpaperScene, Bitmap>> snapshot = Collections.emptyList();

    private WallpaperThumbnails() {}

    /** Start once, independently of any particular bottom sheet's coroutine. */
    public static void warm(List<WallpaperScene> featured) {
        if (scheduled.compareAndSet(false, true)) {
            ForkJoinPool.commonPool().execute(() -> load(featured));
        }
    }

    /** Compose reads the last published result without waiting for an active render. */
    public static List<Pair<WallpaperScene, Bitmap>> initial() {
        List<Pair<WallpaperScene, Bitmap>> current = snapshot;
        for (Pair<WallpaperScene, Bitmap> tile : current) {
            if (tile.getSecond().isRecycled()) {
                List<Pair<WallpaperScene, Bitmap>> valid = new ArrayList<>(current);
                valid.removeIf(item -> item.getSecond().isRecycled());
                return Collections.unmodifiableList(valid);
            }
        }
        return current;
    }

    /** Only the warm-up task and the original Dispatchers.Default producer call this. */
    public static synchronized List<Pair<WallpaperScene, Bitmap>> load(List<WallpaperScene> featured) {
        List<Pair<WallpaperScene, Bitmap>> cached = initial();
        // The built-in featured list is fixed for the lifetime of the process.
        if (cached.size() == featured.size()) return cached;

        List<Pair<WallpaperScene, Bitmap>> result = new ArrayList<>(featured.size());
        next:
        for (WallpaperScene scene : featured) {
            for (Pair<WallpaperScene, Bitmap> tile : cached) {
                if (tile.getFirst() == scene) {
                    result.add(tile);
                    continue next;
                }
            }
            // Retry a failed allocation/render once at a quarter of the pixel count.
            // Leave a failed item out of this snapshot and retry it on next open.
            for (int width = 160; width >= 80; width /= 2) {
                try {
                    Bitmap image = scene.render(width, width * 2);
                    if (image == null || image.isRecycled()) continue;
                    result.add(new Pair<>(scene, image));
                    break;
                } catch (CancellationException cancelled) {
                    throw cancelled;
                } catch (RuntimeException | OutOfMemoryError failed) {
                    if (width == 80) Log.w("Personalize", "Cannot render featured wallpaper", failed);
                }
            }
        }
        snapshot = Collections.unmodifiableList(result);
        return snapshot;
    }
}
