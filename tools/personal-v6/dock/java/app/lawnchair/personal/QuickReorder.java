package app.lawnchair.personal;

import android.animation.ValueAnimator;
import android.content.Context;
import android.os.Bundle;
import android.graphics.drawable.Drawable;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;

/** Local drag surface. Only a completed drop can change the editor draft. */
final class QuickReorder extends ViewGroup {
    interface Drop { void move(int from, int to); }
    private final int cell, gap, slop;
    private final boolean spanish;
    private final Drop drop;
    private final FolderTheme theme;
    private Drawable normal;
    private QuickGrid grid;
    private int count = 1;
    private int pointer = -1, source = -1, target = -1;
    private float downX, downY;
    private boolean dragging;

    QuickReorder(Context context, FolderTheme theme, Drop drop) {
        super(context);
        this.drop = drop;
        this.theme = theme;
        spanish = QuickShortcuts.es(context);
        cell = theme.dp(48);
        gap = theme.dp(4);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        setClipChildren(false);
        setBackground(theme.box(0xff20212b, theme.dp(28)));
        setMotionEventSplittingEnabled(false);
    }

    void addSlot(FrameLayout slot) {
        int index = getChildCount();
        slot.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View v, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(v, info);
                if (index > 0) info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                        AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD,
                        spanish ? "Mover al lugar anterior" : "Move to previous position"));
                if (index + 1 < count) info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                        AccessibilityNodeInfo.ACTION_SCROLL_FORWARD,
                        spanish ? "Mover al lugar siguiente" : "Move to next position"));
            }

            @Override public boolean performAccessibilityAction(View v, int action, Bundle args) {
                if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) return moveBy(index, -1);
                if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) return moveBy(index, 1);
                return super.performAccessibilityAction(v, action, args);
            }
        });
        slot.setOnKeyListener((v, key, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN || !event.isCtrlPressed()) return false;
            int step = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? -1 : 1;
            if (key == KeyEvent.KEYCODE_DPAD_LEFT) return moveBy(index, -step);
            if (key == KeyEvent.KEYCODE_DPAD_RIGHT) return moveBy(index, step);
            return false;
        });
        addView(slot, new LayoutParams(LayoutParams.WRAP_CONTENT, cell));
    }

    private boolean moveBy(int index, int step) {
        int to = index + step;
        if (index >= count || to < 0 || to >= count || source >= 0) return false;
        drop.move(index, to);
        if (getChildAt(index).isFocused()) getChildAt(to).requestFocus();
        return true;
    }

    void display(int visible) {
        if (visible != count) {
            reset();
            count = visible;
            grid = null;
            requestLayout();
        }
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).setVisibility(i < count ? VISIBLE : GONE);
        }
    }

    @Override protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        if (MeasureSpec.getMode(w) == MeasureSpec.UNSPECIFIED) width = count * cell + 2 * gap;
        if (grid == null || grid.width != width) {
            reset();
            grid = new QuickGrid(count, width, cell, gap, getLayoutDirection() == LAYOUT_DIRECTION_RTL);
        }
        for (int i = 0; i < count; i++) {
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(grid.right(i) - grid.left(i), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(cell, MeasureSpec.EXACTLY));
        }
        setMeasuredDimension(width, resolveSize(grid.height, h));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (int i = 0; i < count; i++) {
            int y = grid.top(i);
            getChildAt(i).layout(grid.left(i), y, grid.right(i), y + cell);
        }
    }

    // Intercept at the container so the coordinates remain stable as the views move.
    @Override public boolean onInterceptTouchEvent(MotionEvent event) { return true; }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (grid == null) return false;
        int action = event.getActionMasked();
        float x = event.getX(), y = event.getY();
        if (action == MotionEvent.ACTION_DOWN) {
            reset();
            source = target = grid.hit(x, y);
            if (source < 0) return false;
            pointer = event.getPointerId(0);
            downX = x;
            downY = y;
            if (count > 1) getParent().requestDisallowInterceptTouchEvent(true);
            getChildAt(source).setPressed(true);
            return true;
        }
        if (source < 0) return false;
        if (action == MotionEvent.ACTION_CANCEL || event.getPointerCount() != 1
                || event.getPointerId(0) != pointer || action == MotionEvent.ACTION_POINTER_DOWN) {
            reset();
            return true;
        }
        View item = getChildAt(source);
        float dx = x - downX, dy = y - downY;
        if (!dragging && dx * dx + dy * dy > slop * slop) {
            if (count == 1) { reset(); return true; }
            dragging = true;
            item.setPressed(false);
            normal = item.getBackground();
            item.setBackground(theme.box(item.isSelected() ? 0xffdacfff : 0xff50456f, 24));
            item.setTranslationZ(gap * 2);
            item.setAlpha(.94f);
            item.setScaleX(1.09f);
            item.setScaleY(1.09f);
            item.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        }
        if (dragging && action == MotionEvent.ACTION_MOVE) {
            item.setTranslationX(Math.max(-item.getLeft(), Math.min(getWidth() - item.getRight(), dx)));
            item.setTranslationY(Math.max(-item.getTop(), Math.min(getHeight() - item.getBottom(), dy)));
            int at = grid.hit(x, y);
            if (at != target) {
                target = at;
                shift(at < 0 ? source : at);
            }
        }
        if (action == MotionEvent.ACTION_UP) {
            int from = source, to = grid.hit(x, y);
            boolean moved = dragging;
            reset();
            if (moved && to >= 0 && from != to) drop.move(from, to);
            else if (from == to) item.performClick();
        }
        return true;
    }

    private void shift(int to) {
        boolean animate = ValueAnimator.areAnimatorsEnabled();
        for (int i = 0; i < count; i++) {
            if (i == source) continue;
            int dest = QuickGrid.shifted(i, source, to);
            View v = getChildAt(i);
            float x = grid.left(dest) - v.getLeft(), y = grid.top(dest) - v.getTop();
            v.animate().cancel();
            if (animate) v.animate().translationX(x).translationY(y).setDuration(145).start();
            else { v.setTranslationX(x); v.setTranslationY(y); }
        }
    }

    private void reset() {
        if (source < 0) return;
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        if (dragging) getChildAt(source).setBackground(normal);
        normal = null;
        for (int i = 0; i < count; i++) {
            View v = getChildAt(i);
            v.animate().cancel();
            v.setPressed(false);
            v.setTranslationX(0);
            v.setTranslationY(0);
            v.setTranslationZ(0);
            v.setScaleX(1);
            v.setScaleY(1);
            v.setAlpha(1);
        }
        pointer = source = target = -1;
        dragging = false;
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        if (!focus) reset();
        super.onWindowFocusChanged(focus);
    }

    @Override protected void onDetachedFromWindow() {
        reset();
        super.onDetachedFromWindow();
    }
}
