package app.lawnchair.personal;

import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.view.accessibility.AccessibilityManager;

/** Per-cell touch state. Native keyboard, accessibility and non-touch clicks stay immediate. */
public final class DoubleTapGesture implements Runnable {
    private static final long MENU_WINDOW_MS = 1500;
    private final View cell;
    private final int slop, doubleSlop;
    private String key;
    private Object binding;
    private long firstUp, previewUp = -1;
    private float x, y;
    private boolean tracking, second, posted, consumed, canTap, canHold;
    private HoldPreview preview;
    private ViewParent reserved;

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
            if (key != null && interactive(cell)) {
                boolean tap = AppDoubleTap.enabled(cell, key);
                boolean hold = cell.isLongClickable() && HoldPreview.enabled(cell, key);
                if (tap || hold) {
                    if (state == null) state = new DoubleTapGesture(cell);
                    state.begin(event, key, tap, hold);
                    return state;
                }
            }
        } else if (state != null && state.preview != null) {
            return state.updatePreview(event);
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

    private void begin(MotionEvent event, String newKey, boolean tap, boolean hold) {
        long elapsed = event.getEventTime() - firstUp;
        boolean same = binding == cell.getTag() && newKey.equals(key);
        boolean match = same && tap && posted && !second
                && elapsed >= 0 && elapsed <= ViewConfiguration.getDoubleTapTimeout()
                && near(event, doubleSlop);
        // Only the very next press on this same binding may take the menu shortcut.
        long gap = event.getEventTime() - previewUp;
        boolean menu = same && previewUp >= 0 && gap >= 0 && gap <= MENU_WINDOW_MS;
        // From the second DOWN onwards, a swipe or hold must cancel the first launch too.
        cancel();
        tracking = true;
        second = match;
        canTap = tap;
        canHold = hold && !menu && !match;
        binding = cell.getTag();
        key = newKey;
        x = event.getX();
        y = event.getY();
    }

    private boolean current() {
        return key != null && binding == cell.getTag() && interactive(cell)
                && key.equals(AppDoubleTap.key(cell));
    }

    /** Invoked by the normal launcher or framework long-press timer, never a second timer. */
    public boolean previewLongPress() {
        if (preview != null) return true;
        if (!tracking || !canHold || !current()) return false;
        HoldPreview shown = HoldPreview.show(cell, key);
        if (shown == null) return false;
        if (!tracking || !current()) {
            shown.hide();
            return true;
        }
        preview = shown;
        // Get the first drag MOVE even if Workspace would normally start scrolling.
        reserved = cell.getParent();
        if (reserved != null) reserved.requestDisallowInterceptTouchEvent(true);
        cell.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        return true;
    }

    /** End the optional icon swipe detector's stream once the hold wins. */
    public MotionEvent swipeCancel() {
        long now = SystemClock.uptimeMillis();
        return MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, x, y, 0);
    }

    private void hidePreview() {
        HoldPreview shown = preview;
        ViewParent parent = reserved;
        preview = null;
        reserved = null;
        if (parent != null) parent.requestDisallowInterceptTouchEvent(false);
        if (shown != null) shown.hide();
    }

    private DoubleTapGesture updatePreview(MotionEvent event) {
        int action = event.getActionMasked();
        boolean finger = event.getPointerCount() == 1
                && event.getToolType(0) == MotionEvent.TOOL_TYPE_FINGER
                && (event.getFlags() & MotionEvent.FLAG_CANCELED) == 0;
        boolean move = finger && action == MotionEvent.ACTION_MOVE;
        if (move && near(event, slop) && binding == cell.getTag() && interactive(cell)) return this;
        hidePreview();
        if (finger && action == MotionEvent.ACTION_UP && current()) {
            tracking = false;
            previewUp = event.getEventTime();
        } else {
            boolean drag = move && current() && !near(event, slop);
            // Recursive performLongClick must take the original workspace drag path.
            cancel();
            if (drag) cell.performLongClick();
        }
        // Send TextView and CheckLongPressHelper a CANCEL to suppress a stray click.
        consumed = true;
        return this;
    }

    private boolean finish(MotionEvent event) {
        // A recycled cell must not pass this UP through to the replacement app either.
        if (!current() || (event.getFlags() & MotionEvent.FLAG_CANCELED) != 0) {
            cancel();
            consumed = true;
            return true;
        }
        if (!canTap || event.getEventTime() - event.getDownTime() >= ViewConfiguration.getLongPressTimeout()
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
        tracking = second = posted = consumed = canTap = canHold = false;
        previewUp = -1;
        binding = null;
        key = null;
        hidePreview();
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
