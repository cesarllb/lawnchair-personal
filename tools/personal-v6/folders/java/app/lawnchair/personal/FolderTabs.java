package app.lawnchair.personal;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import java.util.function.IntConsumer;

/** Content-sized labels fill the available width and scroll at large font sizes. */
final class FolderTabs extends HorizontalScrollView {
    private final FolderTheme theme;
    private final Button[] buttons;
    private final Strip strip;
    private final IntConsumer change;
    private int selected = -1;

    // Preserve the native shortcut ids, including direct links to Widgets.
    // Swipes, keyboard focus and accessibility all follow the visual order.
    static int position(int tab) {
        if (tab == FolderSession.STYLE) return FolderSession.SIZE;
        if (tab == FolderSession.SIZE) return FolderSession.STYLE;
        if (tab == FolderSession.POPUP) return FolderSession.BACKGROUND;
        if (tab >= FolderSession.BACKGROUND) return tab + 1;
        return tab;
    }

    private static int tabAt(int index) {
        if (index < FolderSession.BACKGROUND) return position(index);
        return index == FolderSession.BACKGROUND ? FolderSession.POPUP : index - 1;
    }

    FolderTabs(FolderTheme theme, FolderSession session, String[] names, IntConsumer listener) {
        super(theme.context);
        this.theme = theme;
        change = listener;
        setFillViewport(true);
        setHorizontalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
        strip = new Strip();
        buttons = new Button[names.length];
        for (int n = 0; n < names.length; ++n) {
            int i = tabAt(n);
            if (!session.available(i)) continue;
            final int index = i;
            Button tab = theme.button(names[i], () -> {
                if (selected != index) change.accept(index);
            });
            buttons[i] = tab;
            tab.setSingleLine(true);
            tab.setEllipsize(null);
            tab.setMinWidth(theme.dp(48));
            tab.setMinimumWidth(theme.dp(48));
            tab.setTextSize(13);
            tab.setBackground(theme.touch(Color.TRANSPARENT, 24));
            tab.setPadding(theme.dp(10), theme.dp(10), theme.dp(10), theme.dp(10));
            final int column = strip.getChildCount();
            tab.setAccessibilityDelegate(new AccessibilityDelegate() {
                @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.setCollectionItemInfo(AccessibilityNodeInfo.CollectionItemInfo.obtain(
                            0, 1, column, 1, false, host.isSelected()));
                }
            });
            strip.addView(tab, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        addView(strip);
    }

    void move(int step) {
        if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) step *= -1;
        if (selected < 0 || step == 0) return;
        for (int i = position(selected) + step; i >= 0 && i < buttons.length; i += step) {
            int next = tabAt(i);
            if (buttons[next] != null) { change.accept(next); return; }
        }
    }

    void select(int index) {
        int old = selected;
        selected = index;
        for (int i = 0; i < buttons.length; i++) {
            if (buttons[i] == null) continue;
            buttons[i].setSelected(i == index);
            buttons[i].setTextColor(i == index ? theme.accent : theme.quiet);
        }
        strip.show(old, index);
        post(() -> {
            Button b = buttons[selected];
            int target = b.getLeft() + (b.getWidth() - getWidth()) / 2;
            if (old < 0) scrollTo(target, 0);
            else smoothScrollTo(target, 0);
        });
    }

    private final class Strip extends LinearLayout {
        private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        private ValueAnimator animation;
        private float start, width;

        Strip() {
            super(FolderTabs.this.getContext());
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(theme.dp(12), 0, theme.dp(12), 0);
        }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setCollectionInfo(AccessibilityNodeInfo.CollectionInfo.obtain(1, getChildCount(), false,
                    AccessibilityNodeInfo.CollectionInfo.SELECTION_MODE_SINGLE));
        }

        private float center(int i) { return (buttons[i].getLeft() + buttons[i].getRight()) * .5f; }
        private float span(int i) {
            return buttons[i].getWidth() - theme.dp(2);
        }

        void show(int old, int current) {
            if (animation != null) animation.cancel();
            if (old < 0 || getWidth() == 0 || !ValueAnimator.areAnimatorsEnabled()) {
                start = center(current);
                width = span(current);
                invalidate();
                return;
            }
            float from = start, previousWidth = width, target = center(current), nextWidth = span(current);
            animation = ValueAnimator.ofFloat(0f, 1f).setDuration(175);
            animation.addUpdateListener(a -> {
                float t = a.getAnimatedFraction();
                start = from + t * (target - from);
                width = previousWidth + t * (nextWidth - previousWidth);
                invalidate();
            });
            animation.start();
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            if (changed && selected >= 0) show(-1, selected);
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            if (selected >= 0 && width > 0) {
                pen.setColor(theme.selected);
                float margin = theme.dp(5), radius = getHeight() / 2f;
                canvas.drawRoundRect(start - width / 2, margin, start + width / 2,
                        getHeight() - margin, radius, radius, pen);
            }
            super.dispatchDraw(canvas);
        }

        @Override protected void onDetachedFromWindow() {
            if (animation != null) animation.cancel();
            super.onDetachedFromWindow();
        }
    }

    /** A horizontal swipe changes tabs, except inside sliders and switches. */
    static final class Pages extends ScrollView {
        private final FolderTabs rail;
        private final int slop;
        private boolean candidate, swipe, multiple;
        private float x, y;

        Pages(FolderTabs tabs) {
            super(tabs.getContext());
            rail = tabs;
            slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
            setVerticalScrollBarEnabled(false);
        }

        private boolean reserved(View v, float x, float y) {
            if (v instanceof SeekBar || v instanceof Switch || v instanceof HorizontalScrollView) return true;
            if (!(v instanceof ViewGroup)) return false;
            ViewGroup parent = (ViewGroup) v;
            x += v.getScrollX();
            y += v.getScrollY();
            for (int i = parent.getChildCount() - 1; i >= 0; --i) {
                View child = parent.getChildAt(i);
                if (child.getVisibility() == VISIBLE && x >= child.getLeft() && x < child.getRight()
                        && y >= child.getTop() && y < child.getBottom())
                    return reserved(child, x - child.getLeft(), y - child.getTop());
            }
            return false;
        }

        private void track(MotionEvent event) {
            if (!candidate || event.getActionMasked() != MotionEvent.ACTION_MOVE) return;
            float dx = Math.abs(event.getX() - x), dy = Math.abs(event.getY() - y);
            if (dx > slop && dx > dy * 1.6f) swipe = true;
            if (swipe || dy > slop) candidate = false;
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                x = event.getX();
                y = event.getY();
                candidate = !reserved(this, x, y);
                swipe = multiple = false;
            } else if (event.getPointerCount() > 1) {
                candidate = false;
                multiple = true;
            }
            track(event);
            return swipe || super.onInterceptTouchEvent(event);
        }

        boolean preview(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                x = event.getX();
                y = event.getY();
                candidate = true;
                multiple = swipe = false;
            }
            handle(event);
            return true;
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            return handle(event) || super.onTouchEvent(event);
        }

        private boolean handle(MotionEvent event) {
            if (event.getPointerCount() > 1) {
                candidate = false;
                multiple = true;
            }
            track(event);
            if (!swipe) return false;
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_UP) {
                swipe = false;
                float dx = event.getX() - x;
                if (!multiple && action == MotionEvent.ACTION_UP && Math.abs(dx) > Math.max(slop * 3, getWidth() * .16f)
                        && Math.abs(dx) > Math.abs(event.getY() - y) * 1.3f)
                    rail.move(dx < 0 ? 1 : -1);
            }
            return true;
        }
    }
}
