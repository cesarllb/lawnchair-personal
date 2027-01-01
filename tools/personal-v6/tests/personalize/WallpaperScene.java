package app.lawnchair.ui.popup;

import android.graphics.Bitmap;
import app.lawnchair.personal.WallpaperThumbnails;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import kotlin.Pair;

/** Controllable scene renderer for the five Personalize tiles. */
public enum WallpaperScene {
    DAWN, LAGOON, HALO, FERN, BLUE;

    private static final CountDownLatch started = new CountDownLatch(1);
    private static final CountDownLatch release = new CountDownLatch(1);
    private int calls, failures;
    private boolean cancel;

    public Bitmap render(int width, int height) {
        assert (width == 160 || width == 80) && height == width * 2;
        if (this == DAWN && calls == 0) {
            started.countDown();
            try {
                if (!release.await(3, TimeUnit.SECONDS)) throw new AssertionError("Blocked UI read");
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        }
        calls++;
        if (cancel) throw new CancellationException();
        if (failures-- > 0) throw new IllegalStateException("Transient renderer failure");
        return new Bitmap();
    }

    public static void main(String[] args) throws Exception {
        List<WallpaperScene> featured = Arrays.asList(values());
        LAGOON.failures = 1;
        HALO.failures = 2;
        WallpaperThumbnails.warm(featured);
        assert started.await(3, TimeUnit.SECONDS);
        WallpaperThumbnails.warm(featured);
        assert WallpaperThumbnails.initial().isEmpty();
        release.countDown();

        // The user can dismiss the first sheet before its coroutine starts.
        long limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (WallpaperThumbnails.initial().isEmpty() && System.nanoTime() < limit) Thread.sleep(5);
        List<Pair<WallpaperScene, Bitmap>> first = WallpaperThumbnails.initial();
        assert first.size() == 4 && first.get(2).getFirst() == FERN;
        assert LAGOON.calls == 2 && HALO.calls == 2;
        System.out.println("OK independent warm-up, nonblocking read and bounded per-scene retries");

        List<Pair<WallpaperScene, Bitmap>> all = WallpaperThumbnails.load(featured);
        assert all.size() == 5 && all.get(2).getFirst() == HALO;
        assert HALO.calls == 3 && DAWN.calls == 1 && BLUE.calls == 1;
        for (int i = 0; i < 50; i++) {
            assert WallpaperThumbnails.initial() == all;
            assert WallpaperThumbnails.load(featured) == all;
        }
        assert DAWN.calls == 1 && HALO.calls == 3;
        System.out.println("OK missing scene restored in order, 50 reopens without rendering again");

        all.get(3).getSecond().recycled = true;
        assert WallpaperThumbnails.initial().size() == 4;
        FERN.cancel = true;
        try {
            WallpaperThumbnails.load(featured);
            throw new AssertionError("Cancellation swallowed");
        } catch (CancellationException expected) {
            assert FERN.calls == 2;
        }
        FERN.cancel = false;
        List<Pair<WallpaperScene, Bitmap>> restored = WallpaperThumbnails.load(featured);
        assert restored.size() == 5 && restored.get(3).getSecond() != all.get(3).getSecond();
        assert restored.get(0) == all.get(0) && FERN.calls == 3;
        System.out.println("OK cancellation propagated, only recycled image replaced");
    }
}
