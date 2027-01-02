package app.lawnchair.personal;

import android.app.Activity;
import android.os.Looper;
import android.os.MessageQueue;
import android.view.View;
import com.android.launcher3.util.ViewCache;
import java.lang.ref.WeakReference;

/** Prepare only empty, unbound folder tiles. Never load an icon or resolve an app here. */
public final class FolderWarmup implements Runnable, MessageQueue.IdleHandler {
    private final WeakReference<Activity> owner;
    private final WeakReference<ViewCache> pool;
    private final int layout, limit;
    private int count;

    private FolderWarmup(Activity home, ViewCache cache, int id, int size) {
        owner = new WeakReference<>(home);
        pool = new WeakReference<>(cache);
        layout = id;
        limit = Math.min(size, 9);
    }

    public static int capacity(int page) {
        // Allow two ordinary pages. Don't shrink an unusually large stock grid.
        return page + Math.min(page, Math.max(0, 32 - page));
    }

    public static void schedule(Activity home, ViewCache cache, int layout, int page) {
        if (page <= 0 || home.isFinishing() || home.isDestroyed()) return;
        View window = home.getWindow().peekDecorView();
        if (window != null && window.isAttachedToWindow()) {
            window.postDelayed(new FolderWarmup(home, cache, layout, page), 850);
        }
    }

    @Override public void run() {
        Looper.myQueue().addIdleHandler(this);
    }

    @Override public boolean queueIdle() {
        Activity home = owner.get();
        ViewCache cache = pool.get();
        if (home == null || cache == null || home.isDestroyed() || home.isFinishing()) return false;
        View window = home.getWindow().peekDecorView();
        if (window == null || !window.isShown() || !window.hasWindowFocus()
                || TransitionFrames.busy(window)) return false;
        // Stop as soon as the launcher starts consuming or replacing the pool.
        if (count < limit && cache.warmFolderIcon(layout, home, count) && ++count < limit) {
            window.postDelayed(this, 64);
        }
        return false;
    }
}
