package app.lawnchair.personal;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.view.accessibility.AccessibilityManager;
import android.view.animation.DecelerateInterpolator;
import com.android.launcher3.folder.FolderIcon;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import java.util.ArrayList;
import static app.lawnchair.personal.FolderPattern.*;

/** Direct scrolling inside one desktop preview. The native Page still binds the
 * drawables, handles item updates and paints both icons and notification dots. */
public final class FolderScroll implements View.OnAttachStateChangeListener {
    public interface Pages {
        void drawBlock(Canvas canvas, int index, boolean rtl, int ink);
    }

    final LargeFolderGrid.Viewport viewport;
    private final FolderIcon icon;
    private final LargeFolderPanel panel;
    private final ArrayList<?> items;
    private final float end, density;
    private final int slop, flingThreshold;
    private final Paint indicator = new Paint(Paint.ANTI_ALIAS_FLAG);
    private RectF plate, cells;
    private LargeFolderGrid hit;
    private int hitBlock = -1;
    private ValueAnimator coast;
    private VelocityTracker velocity;
    private boolean tracking, moving, blocked, braking;
    private float downX, downY, lastY;

    FolderScroll(FolderIcon icon, LargeFolderPanel panel, int kind, int w, int h, float density) {
        this.icon = icon;
        this.panel = panel;
        this.density = density;
        items = new ArrayList<>(icon.mInfo.getContents());
        int columns = kind == ONE_UI ? 3 : LargeFolderGrid.tracks(w);
        int rows = kind == ONE_UI ? 3 : LargeFolderGrid.tracks(h);
        // The last row of a regular grid should stop at the bottom of the
        // window. Shaped layouts have no uniform rows, so repeat the motif.
        if (kind == CLASSIC || kind == ONE_UI) {
            end = ((items.size() + columns - 1) / columns - rows) / (float) rows;
        } else {
            end = (items.size() - 1) / FolderPattern.capacity(kind, w, h);
        }
        viewport = new LargeFolderGrid.Viewport(h == 1 && (kind == CLASSIC || kind == CAPSULE));
        ViewConfiguration config = ViewConfiguration.get(icon.getContext());
        slop = config.getScaledTouchSlop();
        flingThreshold = Math.max(config.getScaledMinimumFlingVelocity(), Math.round(190 * density));
        icon.addOnAttachStateChangeListener(this);
    }

    void layout(RectF plate, RectF cells) {
        this.plate = plate;
        this.cells = cells;
    }

    private boolean rtl() { return icon.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL; }

    public void draw(Canvas canvas, Pages pages, int ink) {
        if (cells == null || cells.isEmpty()) return;
        int first = (int) viewport.offset;
        boolean rtl = rtl();
        for (int block = first; block <= Math.ceil(viewport.offset); ++block) {
            int saved = canvas.save();
            canvas.translate(0, viewport.shift(block) * cells.height());
            pages.drawBlock(canvas, block, rtl, ink);
            canvas.restoreToCount(saved);
        }
        float track = cells.height() * .46f;
        float length = Math.max(track * .18f, track / (1 + end));
        float top = cells.centerY() - track / 2;
        float r = Math.min(density, plate.width() * .009f);
        float x = rtl ? plate.left + 2.5f * r : plate.right - 2.5f * r;
        indicator.setColor(ink);
        indicator.setAlpha(48);
        canvas.drawRoundRect(x - r, top, x + r, top + track, r, r, indicator);
        top += (track - length) * viewport.offset / end;
        indicator.setAlpha(185);
        canvas.drawRoundRect(x - r, top, x + r, top + length, r, r, indicator);
    }

    public WorkspaceItemInfo itemAt(float x, float y) {
        if (cells == null || !cells.contains(x, y)) return null;
        float local = (y - cells.top) / cells.height();
        int block = (int) Math.floor(viewport.offset + local);
        if (block < (int) viewport.offset || block > Math.ceil(viewport.offset)) return null;
        if (hitBlock != block) {
            hitBlock = block;
            hit = panel.page(block);
        }
        hit.iconSize(cells.width(), cells.height());
        int slot = hit.indexAt((x - cells.left) / cells.width(), local - viewport.shift(block), rtl());
        if (slot < 0) return null;
        Object item = items.get(hit.start() + slot);
        return item instanceof WorkspaceItemInfo ? (WorkspaceItemInfo) item : null;
    }

    private void setOffset(float value) {
        float next = Math.max(0, Math.min(end, value));
        float old = viewport.offset;
        if (old == next) return;
        viewport.offset = next;
        if ((old == 0) != (next == 0)) panel.refreshOutline();
        icon.invalidate();
    }

    private void disallow(boolean value) {
        ViewParent parent = icon.getParent();
        if (parent != null) parent.requestDisallowInterceptTouchEvent(value);
    }

    /** Taps and stationary long presses are owned by FolderIcon. Once dragging,
     * cancel its press even at an end stop, on reversal or with a second finger. */
    public boolean intercept(MotionEvent event, boolean longPressed) {
        int action = event.getActionMasked();
        float x = event.getX(), y = event.getY();
        if (action == MotionEvent.ACTION_DOWN) {
            release();
            boolean running = coast != null && coast.isRunning();
            stop();
            if (cells == null || cells.isEmpty() || !plate.contains(x, y)) return false;
            AccessibilityManager a = icon.getContext().getSystemService(AccessibilityManager.class);
            if (a != null && a.isTouchExplorationEnabled()) return false;
            tracking = true;
            braking = running;
            downX = x;
            downY = lastY = y;
            velocity = VelocityTracker.obtain();
            velocity.addMovement(event);
            disallow(true);
            return false;
        }
        if (action == MotionEvent.ACTION_CANCEL || longPressed) {
            release();
            return false;
        }
        if (blocked) return true;
        if (!tracking) return false;
        float dx = Math.abs(x - downX), dy = Math.abs(y - downY);
        if (event.getPointerCount() != 1 || !moving && dx > slop && dx >= dy) {
            release();
            blocked = true;
            return true;
        }
        velocity.addMovement(event);
        if (!moving && dy > slop) {
            moving = true;
            lastY = downY + Math.copySign(slop, y - downY);
        }
        if (moving) {
            setOffset(viewport.offset + (lastY - y) / (cells.height() * viewport.step));
            lastY = y;
        }
        boolean consumed = moving || braking;
        if (action == MotionEvent.ACTION_UP) {
            if (moving) {
                velocity.computeCurrentVelocity(1000);
                fling(-velocity.getYVelocity());
            }
            release();
        }
        return consumed;
    }

    private void fling(float speed) {
        if (Math.abs(speed) < flingThreshold || !ValueAnimator.areAnimatorsEnabled()) return;
        float start = viewport.offset;
        float travel = speed * .125f / (cells.height() * viewport.step);
        float target = Math.max(0, Math.min(end, start + Math.max(-1.5f, Math.min(1.5f, travel))));
        if (target == start) return;
        coast = ValueAnimator.ofFloat(start, target);
        coast.setDuration(250);
        coast.setInterpolator(new DecelerateInterpolator());
        coast.addUpdateListener(value -> setOffset((Float) value.getAnimatedValue()));
        coast.start();
    }

    private void stop() {
        if (coast != null) coast.cancel();
        coast = null;
    }

    public void release() {
        if (tracking) disallow(false);
        if (velocity != null) velocity.recycle();
        velocity = null;
        tracking = moving = braking = blocked = false;
    }

    @Override public void onViewAttachedToWindow(View view) {}
    @Override public void onViewDetachedFromWindow(View view) { release(); stop(); }

    public void dispose() {
        release();
        stop();
        icon.removeOnAttachStateChangeListener(this);
    }
}
