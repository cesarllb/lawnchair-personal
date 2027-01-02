package app.lawnchair.personal;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.app.Activity;
import android.os.SystemClock;
import android.view.View;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;

/** UI thread only. Index by window so a recreated launcher never inherits a pause. */
public final class TransitionFrames implements Runnable {
    private static final WeakHashMap<View, TransitionFrames> windows = new WeakHashMap<>();
    private final WeakReference<View> host;
    private long lastUpdate;
    private int folders;
    private boolean drawer;

    private TransitionFrames(View window) { host = new WeakReference<>(window); }

    // A controller can be disposed partway through a gesture. Never leave the
    // desktop paused indefinitely if the final progress event goes missing.
    @Override public void run() {
        View window = host.get();
        if (!drawer || window == null) return;
        long remaining = lastUpdate + 250 - SystemClock.uptimeMillis();
        if (remaining > 0) window.postDelayed(this, remaining);
        else {
            drawer = false;
            window.postInvalidateOnAnimation();
        }
    }

    private static TransitionFrames state(View window) {
        TransitionFrames value = windows.get(window);
        if (value == null) {
            value = new TransitionFrames(window);
            windows.put(window, value);
        }
        return value;
    }

    public static boolean busy(View root) {
        if (root == null) return false;
        TransitionFrames value = windows.get(root.getRootView());
        return value != null && (value.drawer || value.folders != 0);
    }

    public static void drawer(Activity home, float amount) {
        View window = home.getWindow().peekDecorView();
        if (window == null) return;
        TransitionFrames value = state(window);
        boolean moving = amount > 0f && amount < 1f;
        if (moving) value.lastUpdate = SystemClock.uptimeMillis();
        if (value.drawer == moving) return;
        value.drawer = moving;
        if (moving) window.postDelayed(value, 250);
        else {
            window.removeCallbacks(value);
            window.postInvalidateOnAnimation();
        }
    }

    // Capture the window at start. On close, the native end listener can already
    // have removed the folder by the time this listener receives the callback.
    public static void watch(View folder, Animator animator) {
        animator.addListener(new AnimatorListenerAdapter() {
            private View window;
            @Override public void onAnimationStart(Animator animation) {
                if (window != null || !folder.isAttachedToWindow()) return;
                window = folder.getRootView();
                state(window).folders++;
            }
            @Override public void onAnimationCancel(Animator animation) { finish(); }
            @Override public void onAnimationEnd(Animator animation) { finish(); }
            private void finish() {
                if (window == null) return;
                View current = window;
                window = null;
                if (--state(current).folders == 0) current.postInvalidateOnAnimation();
            }
        });
    }
}
