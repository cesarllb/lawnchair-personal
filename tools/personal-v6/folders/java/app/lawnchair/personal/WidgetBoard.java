package app.lawnchair.personal;

import android.appwidget.AppWidgetHostView;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.ScrollView;
import app.lawnchair.personal.WidgetGrid.Box;
import java.util.List;

import static app.lawnchair.personal.WidgetGrid.COLS;
import static app.lawnchair.personal.WidgetGrid.GAP;
import static app.lawnchair.personal.WidgetGrid.STEP;

/** The same live children and coordinate system are used for reading and editing.
 * During a drag only bounds change. Never allocate IDs, bind providers or write
 * preferences from onMeasure, onLayout or a pointer MOVE. */
final class WidgetBoard extends ViewGroup {
    interface Listener {
        boolean canEdit();
        void selected(int at);
        void stale();
    }
    private final FolderTheme theme;
    private final ScrollView scroll;
    private final QuickWidgetGroup group;
    private final List<Integer> items;
    private final Listener listener;
    private final boolean editing;
    private final int[] ids;
    private final AppWidgetHostView[] hosts;
    private final int slop;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private Box[] boxes, start;
    private int selected, pressed = -1, initialScroll;
    private boolean resizing, dragging, intercept;
    private float downX, downY, fingerX, fingerY;
    private int edge;
    private boolean revealPending, opening = true;
    private final int[] sentWidths, sentHeights;
    private boolean popupDraft;

    WidgetBoard(FolderTheme theme, ScrollView scroll, QuickWidgetGroup group, List<Integer> items,
                int[] heights, int focus, boolean editing, Listener listener) {
        super(theme.context);
        this.theme = theme;
        this.scroll = scroll;
        this.group = group;
        this.items = items;
        this.editing = editing;
        this.listener = listener;
        slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
        selected = Math.max(0, items.indexOf(focus));
        int n = items.size();
        ids = new int[n];
        hosts = new AppWidgetHostView[n];
        sentWidths = new int[n];
        sentHeights = new int[n];
        Box[] saved = new Box[n];
        for (int i = 0; i < n; i++) {
            int index = items.get(i);
            ids[i] = group.id(index);
            saved[i] = WidgetGrid.decode(group.frame(index), ids[i]);
        }
        boxes = WidgetGrid.arrange(saved, heights);
        setWillNotDraw(!editing);
    }

    boolean editing() { return editing; }
    int current() { return selected; }
    int index() { return items.get(selected); }
    int id() { return ids[selected]; }
    Box bounds() { return boxes[selected]; }

    void card(ViewGroup card, String label) {
        int at = getChildCount();
        if (editing) {
            card.setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
            card.setFocusable(true);
            card.setContentDescription(label);
            card.setSelected(selected == at);
            card.setOnClickListener(v -> select(at));
        }
        addView(card);
    }

    void host(int at, AppWidgetHostView view) {
        hosts[at] = view;
        if (editing) view.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        view.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            if (!dragging && (r-l != or-ol || b-t != ob-ot)) reportSize(at);
        });
    }

    // The outer popup can change width on every MOVE. Resume only after its
    // final (or restored) size has been laid out, reusing the normal dedup check.
    void pauseSizes(boolean paused) {
        popupDraft = paused;
        if (!paused) for (int i = 0; i < hosts.length; ++i) reportSize(i);
    }

    private void reportSize(int at) {
        if (popupDraft) return;
        AppWidgetHostView view = hosts[at];
        if (view == null || !view.isAttachedToWindow()) return;
        int w = view.getWidth(), h = view.getHeight();
        if (w <= 0 || h <= 0 || (sentWidths[at] == w && sentHeights[at] == h)) return;
        sentWidths[at] = w;
        sentHeights[at] = h;
        QuickWidgets.updateSize(view, theme);
    }

    private void select(int at) {
        getChildAt(selected).setSelected(false);
        selected = at;
        getChildAt(at).setSelected(true);
        listener.selected(at);
        invalidate();
    }

    private int px(int dp) { return theme.dp(dp); }
    private int left(int col, int width) {
        return Math.round(col * (width + px(GAP)) / (float) COLS);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        for (int i = 0; i < boxes.length; i++) {
            Box box = boxes[i];
            int width = Math.max(1, left(box.x + box.w, w) - left(box.x, w) - px(GAP));
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(px(box.h), MeasureSpec.EXACTLY));
        }
        // Preserve the scroll range while moving the last card toward the top.
        int height = WidgetGrid.height(boxes);
        if (start != null) height = Math.max(height, WidgetGrid.height(start));
        setMeasuredDimension(w, px(height + (editing ? 48 : 0)));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (int i = 0; i < boxes.length; i++) {
            View child = getChildAt(i);
            int x = left(boxes[i].x, r-l), y = px(boxes[i].y);
            child.layout(x, y, x + child.getMeasuredWidth(), y + child.getMeasuredHeight());
        }
        if (revealPending || opening) {
            boolean focus = revealPending;
            opening = revealPending = false;
            post(() -> {
                if (!isAttachedToWindow() || dragging) return;
                if (focus) {
                    View v = getChildAt(selected);
                    int top = getTop() + v.getTop(), bottom = getTop() + v.getBottom();
                    if (top < scroll.getScrollY() || bottom > scroll.getScrollY() + scroll.getHeight())
                        scroll.scrollTo(0, Math.max(0, Math.min(top, bottom - scroll.getHeight())));
                } else {
                    int first = getHeight();
                    for (int i = 0; i < getChildCount(); ++i) first = Math.min(first, getChildAt(i).getTop());
                    if (getTop()+first > scroll.getHeight()-px(64)) scroll.scrollTo(0, first);
                }
            });
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        if (!editing) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(theme.line);
        int step = Math.max(1, px(16));
        int top = Math.max(0, scroll.getScrollY() - getTop());
        int end = Math.min(getHeight(), top + scroll.getHeight() + step);
        for (int y = top - top % step; y < end; y += step) {
            for (int i = 1; i < COLS; i++)
                canvas.drawCircle(left(i, getWidth()) - px(4), y, theme.density, paint);
        }
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (!editing) return;
        View child = getChildAt(selected);
        float d = theme.density, x = child.getRight() - px(19), y = child.getBottom() - px(19);
        rect.set(child.getLeft()+d, child.getTop()+d, child.getRight()-d, child.getBottom()-d);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(theme.accent);
        paint.setStrokeWidth(2*d);
        canvas.drawRoundRect(rect, px(21), px(21), paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(x, y, px(17), paint);
        paint.setColor(theme.onAccent);
        paint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(x-7*d,y+5*d,x+5*d,y-7*d,paint);
        canvas.drawLine(x,y+6*d,x+6*d,y,paint);
    }

    private boolean commit(boolean reset) {
        if (!listener.canEdit()) return false;
        String[] frames = new String[boxes.length];
        if (!reset) for (int i = 0; i < boxes.length; i++)
            frames[i] = WidgetGrid.encode(boxes[i], ids[i]);
        return group.place(items, ids, frames);
    }

    boolean reset() { return commit(true); }

    void adjust(Box requested) {
        if (start != null) return;
        boxes = WidgetGrid.drag(boxes, selected, requested);
        if (!commit(false)) { listener.stale(); return; }
        requestLayout();
        invalidate();
        listener.selected(selected);
        reveal();
    }

    void reveal() {
        revealPending = true;
        requestLayout();
    }

    private void disallow(boolean block) {
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(block);
    }

    // In edit mode remote actions must never fire. A swipe on an unselected
    // card scrolls the list. A tap selects it for moving or resizing.
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (!editing) return super.dispatchTouchEvent(e);
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (pressed >= 0) finish(false);
            if (!listener.canEdit()) return false;
            downX = e.getX();
            downY = e.getY();
            initialScroll = scroll.getScrollY();
            for (int i = 0; i < boxes.length; i++) {
                View v = getChildAt(i);
                if (downX < v.getLeft() || downX >= v.getRight()
                        || downY < v.getTop() || downY >= v.getBottom()) continue;
                pressed = i;
                intercept = i == selected;
                resizing = intercept && downX >= v.getRight()-px(48) && downY >= v.getBottom()-px(48);
                // On a tall card the header moves the widget while its body
                // scrolls to reveal the bottom-right resize handle.
                if (!resizing && v.getHeight() > scroll.getHeight() - px(16)
                        && downY >= v.getTop()+px(44)) intercept = false;
                if (intercept) disallow(true);
                return true;
            }
            return false;
        }
        if (pressed < 0) return false;
        if (e.getPointerCount() != 1 || action == MotionEvent.ACTION_CANCEL) {
            finish(false);
            return true;
        }
        fingerX = e.getX();
        fingerY = e.getY() - scroll.getScrollY() + initialScroll;
        boolean moved = Math.abs(fingerX-downX) > slop || Math.abs(fingerY-downY) > slop;
        if (action == MotionEvent.ACTION_MOVE && intercept && (dragging || moved)) {
            if (!dragging) { dragging = true; start = boxes; }
            preview();
            int localY = Math.round(e.getY()) + getTop() - scroll.getScrollY();
            int border = Math.min(px(36), scroll.getHeight()/5);
            int direction = localY < border ? -1 : localY > scroll.getHeight()-border ? 1 : 0;
            if (direction != edge) {
                edge = direction;
                removeCallbacks(pan);
                if (edge != 0) postOnAnimation(pan);
            }
        } else if (action == MotionEvent.ACTION_UP) {
            if (!dragging && !moved) getChildAt(pressed).performClick();
            if (dragging) preview();
            finish(true);
        }
        return true;
    }

    private final Runnable pan = new Runnable() {
        @Override public void run() {
            if (!dragging || edge == 0 || !isAttachedToWindow()) return;
            int before = scroll.getScrollY();
            scroll.scrollBy(0, edge * px(5));
            if (scroll.getScrollY() != before) {
                preview();
                postOnAnimation(this);
            }
        }
    };

    private void preview() {
        Box b = start[selected];
        int dx = Math.round((fingerX-downX) * COLS / (getWidth()+px(GAP)));
        int dy = STEP * Math.round((fingerY-downY + scroll.getScrollY()-initialScroll) / (theme.density * STEP));
        Box requested = resizing
                ? new Box(b.x, b.y, Math.min(COLS-b.x, b.w+dx), b.h+dy)
                : new Box(b.x+dx, b.y+dy, b.w, b.h);
        Box[] next = WidgetGrid.drag(start, selected, requested);
        if (java.util.Arrays.equals(boxes, next)) return;
        boxes = next;
        requestLayout();
        invalidate();
    }

    private void finish(boolean save) {
        removeCallbacks(pan);
        edge = 0;
        pressed = -1;
        disallow(false);
        if (!dragging) return;
        dragging = false;
        boolean stale = save && !commit(false);
        if (!save || stale) boxes = start;
        start = null;
        requestLayout();
        invalidate();
        if (stale) { listener.stale(); return; }
        listener.selected(selected);
        // A settled drag may not trigger another layout callback; report once.
        postOnAnimation(() -> {
            if (!dragging && isAttachedToWindow()) reportSize(selected);
        });
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(pan);
        super.onDetachedFromWindow();
    }
}
