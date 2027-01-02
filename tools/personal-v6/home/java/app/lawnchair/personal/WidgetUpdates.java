package app.lawnchair.personal;

import android.appwidget.AppWidgetHostView;
import android.os.SystemClock;
import android.view.View;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

/** Recovery for interrupted launcher transitions. RemoteViews stay in the native host. */
public final class WidgetUpdates implements Runnable {
    public interface Target {
        void endDeferringUpdates();
    }

    public interface Listener {
        boolean wantsWidgetUpdates(int flags);
        void startListening();
        void stopListening();
    }

    // LauncherWidgetHolder flags. Keep its virtual shouldListen() for the start policy.
    private static final int LISTENING = 1;
    private static final int STARTED = 4;

    public static void reconcile(Executor executor, AtomicInteger flags, Listener listener) {
        // Read the flags on the same serial executor that commits start/stop. If HOME
        // wins the race with a queued stop, the stale stop becomes a no-op.
        executor.execute(() -> {
            int current = flags.get();
            if ((current & LISTENING) == 0) {
                if (listener.wantsWidgetUpdates(current)) listener.startListening();
            } else if ((current & STARTED) == 0) {
                listener.stopListening();
            }
        });
    }

    private final AppWidgetHostView view;
    private long deadline;
    private int widgetId;
    private boolean posted;

    public WidgetUpdates(AppWidgetHostView view) {
        this.view = view;
    }

    /** Only a real update deferred by the host can arm this fallback. */
    public void pending(long until) {
        widgetId = view.getAppWidgetId();
        if (deadline != until) {
            pause();
            deadline = until;
        }
        resume();
    }

    public void extend(long until) {
        if (deadline != 0) pending(until);
    }

    public void pause() {
        if (posted) view.removeCallbacks(this);
        posted = false;
    }

    public void cancel() {
        pause();
        deadline = 0;
    }

    private boolean active() {
        return view.isAttachedToWindow() && view.getWindowVisibility() == View.VISIBLE
                && view.getAppWidgetId() == widgetId;
    }

    public void resume() {
        if (deadline == 0 || posted || !active()) return;
        // A zero delay still posts, avoiding reentrant child changes during attach.
        posted = view.postDelayed(this, Math.max(0, deadline - SystemClock.uptimeMillis()));
    }

    @Override public void run() {
        posted = false;
        if (deadline == 0 || !active() || SystemClock.uptimeMillis() < deadline) return;
        deadline = 0;
        ((Target) view).endDeferringUpdates();
    }
}
