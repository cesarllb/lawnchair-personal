package app.lawnchair.personal;

import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** Drag within the stack, leaving the real workspace host fixed at index zero. */
final class StackDrag extends View.AccessibilityDelegate implements View.OnTouchListener {
    private final StackEditor editor;
    private final LinearLayout rows;
    private final ScrollView scroll;
    private final int id, index, slop;
    private int target, startScroll;
    private float start;
    private boolean dragging;

    StackDrag(StackEditor editor, LinearLayout rows, ScrollView scroll, int id, int index, View handle) {
        this.editor = editor;
        this.rows = rows;
        this.scroll = scroll;
        this.id = id;
        this.index = index;
        slop = ViewConfiguration.get(editor).getScaledTouchSlop();
        handle.setAccessibilityDelegate(this);
        handle.setOnTouchListener(this);
        handle.setOnKeyListener((v, code, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (code == KeyEvent.KEYCODE_DPAD_UP) return change(-1);
            return code == KeyEvent.KEYCODE_DPAD_DOWN && change(1);
        });
    }

    @Override public boolean onTouch(View handle, MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            start = event.getRawY();
            startScroll = scroll.getScrollY();
            target = index;
            rows.requestDisallowInterceptTouchEvent(true);
            return true;
        }
        View item = rows.getChildAt(index);
        if (item == null) return false;
        if (action == MotionEvent.ACTION_MOVE && event.getPointerCount() == 1) {
            float delta = event.getRawY() - start;
            if (!dragging && Math.abs(delta) <= slop) return true;
            if (!dragging) {
                dragging = true;
                handle.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                item.setTranslationZ(slop);
            }
            int[] location = new int[2];
            scroll.getLocationOnScreen(location);
            float y = event.getRawY() - location[1];
            if (y < item.getHeight() / 2f) scroll.scrollBy(0, -slop);
            else if (y > scroll.getHeight() - item.getHeight() / 2f) scroll.scrollBy(0, slop);
            float top = item.getTop() + delta + scroll.getScrollY() - startScroll;
            top = Math.max(rows.getChildAt(1).getTop(), Math.min(rows.getHeight() - item.getHeight(), top));
            item.setTranslationY(top - item.getTop());
            int to = 1;
            for (int i = 2; i < rows.getChildCount(); i++) {
                if (top + item.getHeight() / 2f >= rows.getChildAt(i).getTop()) to = i;
            }
            if (target != to) {
                target = to;
                int shift = rows.getChildAt(2).getTop() - rows.getChildAt(1).getBottom() + item.getHeight();
                for (int i = 1; i < rows.getChildCount(); i++) {
                    if (i == index) continue;
                    int offset = i > index && i <= to ? -shift : i < index && i >= to ? shift : 0;
                    rows.getChildAt(i).animate().translationY(offset).setDuration(140).start();
                }
            }
        } else if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_POINTER_DOWN) {
            rows.requestDisallowInterceptTouchEvent(false);
            for (int i = 1; i < rows.getChildCount(); i++) {
                View v = rows.getChildAt(i);
                v.animate().cancel();
                v.setTranslationZ(0);
                v.setTranslationY(0);
            }
            if (action == MotionEvent.ACTION_UP && dragging && target != index) editor.move(id, target - 1);
            dragging = false;
            return true;
        }
        return true;
    }

    private boolean change(int step) {
        if (index + step < 1 || index + step >= rows.getChildCount()) return false;
        editor.move(id, index + step - 1);
        return true;
    }

    @Override public void onInitializeAccessibilityNodeInfo(View v, AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(v, info);
        if (index > 1) info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD, editor.text("Subir", "Move up")));
        if (index + 1 < rows.getChildCount()) info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, editor.text("Bajar", "Move down")));
    }

    @Override public boolean performAccessibilityAction(View v, int action, Bundle args) {
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) return change(-1);
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) return change(1);
        return super.performAccessibilityAction(v, action, args);
    }
}
