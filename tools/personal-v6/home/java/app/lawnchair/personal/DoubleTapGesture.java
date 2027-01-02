package app.lawnchair.personal;

import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityManager;

/** Per-cell touch state. Native keyboard, accessibility and non-touch clicks stay immediate. */
public final class DoubleTapGesture implements Runnable {
    private final View cell;
    private final int slop, doubleSlop;
    private String key;
    private Object binding;
    private long firstUp;
    private float x, y;
    private boolean tracking, second, posted, consumed;

    private DoubleTapGesture(View cell) {
        this.cell = cell;
        ViewConfiguration config = ViewConfiguration.get(cell.getContext());
        slop = config.getScaledTouchSlop();
        doubleSlop = config.getScaledDoubleTapSlop();
    }

    private static boolean interactive(View cell) {
        if (!cell.isEnabled() || !cell.isClickable() || !cell.hasOnClickListeners()
                || !cell.isAttachedToWindow() || !cell.isShown() || !cell.hasWindowFocus()) return false;
        AccessibilityManager manager = cell.getContext().getSystemService(AccessibilityManager.class);
        return manager == null || !manager.isTouchExplorationEnabled();
    }

    /** Called after the launcher's own hit and swipe checks, before TextView sees the event. */
    public static DoubleTapGesture touch(View cell, MotionEvent event, DoubleTapGesture state) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN && event.getPointerCount() == 1
                && event.getToolType(0) == MotionEvent.TOOL_TYPE_FINGER) {
            String key = AppDoubleTap.key(cell);
            if (key != null && AppDoubleTap.enabled(cell, key) && interactive(cell)) {
                if (state == null) state = new DoubleTapGesture(cell);
                state.begin(event, key);
                return state;
            }
        } else if (state != null && state.tracking && event.getPointerCount() == 1
                && (action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP)
                && state.near(event, state.slop)) {
            if (action == MotionEvent.ACTION_MOVE || state.finish(event)) return state;
        }
        if (state != null) state.cancel();
        return null;
    }

    private boolean near(MotionEvent event, int radius) {
        float dx = x - event.getX(), dy = y - event.getY();
        return dx * dx + dy * dy <= radius * radius;
    }

    private void begin(MotionEvent event, String newKey) {
        long elapsed = event.getEventTime() - firstUp;
        boolean match = posted && !second && binding == cell.getTag() && newKey.equals(key)
                && elapsed >= 0 && elapsed <= ViewConfiguration.getDoubleTapTimeout()
                && near(event, doubleSlop);
        // From the second DOWN onwards, a swipe or hold must cancel the first launch too.
        cancel();
        tracking = true;
        second = match;
        binding = cell.getTag();
        key = newKey;
        x = event.getX();
        y = event.getY();
    }

    private boolean current() {
        return binding == cell.getTag() && interactive(cell) && key.equals(AppDoubleTap.key(cell));
    }

    private boolean finish(MotionEvent event) {
        // A recycled cell must not pass this UP through to the replacement app either.
        if (!current() || (event.getFlags() & MotionEvent.FLAG_CANCELED) != 0) {
            cancel();
            consumed = true;
            return true;
        }
        if (event.getEventTime() - event.getDownTime() >= ViewConfiguration.getLongPressTimeout()
                || !AppDoubleTap.enabled(cell, key)) return false;
        tracking = false;
        firstUp = event.getEventTime();
        long delay = second ? 0 : Math.max(0, firstUp + ViewConfiguration.getDoubleTapTimeout()
                - SystemClock.uptimeMillis());
        // Posting also lets the native press helpers finish cancelling before any launch.
        posted = cell.postDelayed(this, delay);
        consumed = posted;
        return consumed;
    }

    public boolean consumed() {
        return consumed;
    }

    public void cancel() {
        if (posted) cell.removeCallbacks(this);
        tracking = second = posted = consumed = false;
        binding = null;
        key = null;
    }

    @Override public void run() {
        if (!posted) return;
        boolean valid = current();
        boolean twice = second;
        String actionKey = key;
        posted = false;
        cancel();
        if (valid && (!twice || !AppDoubleTap.enabled(cell, actionKey)
                || !AppDoubleTap.run(cell, actionKey))) cell.performClick();
    }
}
