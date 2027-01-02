package app.lawnchair.personal;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.view.accessibility.AccessibilityManager;
import android.view.animation.DecelerateInterpolator;
import com.android.launcher3.folder.FolderIcon;
import com.android.launcher3.model.data.FolderInfo;
import com.android.launcher3.model.data.ItemInfo;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import java.util.ArrayList;
import java.util.function.Predicate;

/** A rotating desktop preview. The normal FolderIcon still owns taps, long press and drag. */
public final class RadialFolder implements View.OnAttachStateChangeListener {
    private final FolderIcon icon;
    private final ArrayList<ItemInfo> entries;
    private final OrbitWheel wheel;
    private final LargeFolderGrid grid;
    private final Slot[] slots;
    private final int slop;
    private final AccessibilityManager accessibility;
    private RectF cells;
    private ValueAnimator coast;
    private boolean tracking, braking, blocked;
    private int pressed = -1;

    RadialFolder(FolderIcon icon, LargeFolderGrid grid) {
        this.icon = icon;
        this.grid = grid;
        entries = new ArrayList<>(icon.mInfo.getContents());
        wheel = new OrbitWheel(entries.size());
        slop = ViewConfiguration.get(icon.getContext()).getScaledTouchSlop();
        accessibility = icon.getContext().getSystemService(AccessibilityManager.class);
        slots = new Slot[wheel.slots];
        for (int i = 0; i < slots.length; i++) slots[i] = new Slot();
        icon.addOnAttachStateChangeListener(this);
        if (icon.isAttachedToWindow()) bind();
    }

    private final class Slot {
        private final FolderIcons loader = new FolderIcons();
        private Drawable drawable;
        private ItemInfo item;

        void bind(ItemInfo next) {
            if (item == next) return;
            clear();
            item = next;
            if (next instanceof WorkspaceItemInfo) {
                loader.bind(icon.getContext(), (WorkspaceItemInfo) next, this::show);
            } else if (next instanceof FolderInfo) {
                show(NestedFolders.badge(icon.getContext(), (FolderInfo) next, 128));
            }
        }

        void show(Drawable next) {
            if (drawable != null) drawable.setCallback(null);
            drawable = next;
            drawable.setCallback(icon);
            icon.invalidate();
        }

        void clear() {
            loader.clear();
            if (drawable != null) drawable.setCallback(null);
            drawable = null;
            item = null;
        }
    }

    private void bind() {
        // Only the slot crossing twelve o'clock changes during a normal step.
        for (int i = 0; i < slots.length; i++) slots[i].bind(entries.get(wheel.item(i)));
    }

    public boolean owns(Drawable drawable) {
        for (Slot slot : slots) if (slot.drawable == drawable) return true;
        return false;
    }

    public void update(Predicate<ItemInfo> changed) {
        for (Slot slot : slots) {
            if (slot.item != null && (slot.item instanceof FolderInfo || changed.test(slot.item))) {
                ItemInfo entry = slot.item;
                slot.clear();
                slot.bind(entry);
            }
        }
    }

    void layout(RectF bounds) { cells = bounds; }

    private int slotAt(float x, float y) {
        if (cells == null || cells.isEmpty()) return -1;
        return grid.indexAt((x - cells.left) / cells.width(), (y - cells.top) / cells.height(), false);
    }

    // A tap on a nested folder or in the middle follows the normal full-folder path.
    public WorkspaceItemInfo itemAt(float x, float y) {
        int slot = slotAt(x, y);
        if (slot < 0) return null;
        ItemInfo item = entries.get(wheel.item(slot));
        return item instanceof WorkspaceItemInfo ? (WorkspaceItemInfo) item : null;
    }

    int index(int slot) { return wheel.item(slot); }
    float opacity(int slot) { return wheel.opacity(slot); }

    void draw(Canvas canvas, LargeFolderPanel panel) {
        float size = grid.iconSize(cells.width(), cells.height());
        for (int i = 0; i < slots.length; i++) {
            Drawable image = slots[i].drawable;
            if (image == null) continue;
            int side = Math.round(size * (pressed == i && icon.isPressed() ? .90f : 1f));
            int x = Math.round(cells.left + grid.centerX(i, false) * cells.width() - side * .5f);
            int y = Math.round(cells.top + grid.centerY(i) * cells.height() - side * .5f);
            image.setBounds(x, y, x + side, y + side);
            int original = image.getAlpha(), alpha = Math.round(original * opacity(i));
            if (alpha != original) image.setAlpha(alpha);
            image.draw(canvas);
            if (alpha != original) image.setAlpha(original);
        }
        panel.badges(canvas, grid, 0, 0, icon.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
    }

    /** Consume only rotations and braking. A stationary finger can still start Resize. */
    public boolean intercept(MotionEvent event, boolean longPressed) {
        int action = event.getActionMasked();
        if (cells == null || cells.isEmpty()) return false;
        float x = event.getX() - cells.centerX(), y = event.getY() - cells.centerY();
        float side = Math.min(cells.width(), cells.height());
        if (action == MotionEvent.ACTION_DOWN) {
            release();
            blocked = false;
            if (accessibility != null && accessibility.isTouchExplorationEnabled()) return false;
            tracking = OrbitLayout.onRing(x, y, side);
            braking = tracking && coast != null;
            if (coast != null) {
                stop();
                turn(Math.round(wheel.position()));
            }
            if (tracking) {
                pressed = slotAt(event.getX(), event.getY());
                wheel.begin(x, y, event.getEventTime());
                disallow(true);
            }
            return false;
        }
        if (action == MotionEvent.ACTION_CANCEL || longPressed) {
            release();
            blocked = false;
            return false;
        }
        if (blocked) return true;
        if (!tracking) return false;
        if (event.getPointerCount() != 1) {
            release();
            blocked = true;
            return true;
        }
        int radius = Math.round(side * OrbitLayout.ORBIT);
        for (int i = 0; i < event.getHistorySize(); i++) {
            wheel.move(event.getHistoricalX(i) - cells.centerX(), event.getHistoricalY(i) - cells.centerY(),
                    event.getHistoricalEventTime(i), slop, radius);
        }
        wheel.move(x, y, event.getEventTime(), slop, radius);
        boolean consume = wheel.dragged() || braking;
        if (wheel.dragged()) {
            pressed = -1;
            turn(wheel.position());
        }
        if (action == MotionEvent.ACTION_UP) {
            double target = wheel.release(true);
            tracking = false;
            disallow(false);
            if (consume) settle(target);
        }
        return consume;
    }

    private void disallow(boolean disallow) {
        ViewParent parent = icon.getParent();
        if (parent != null) parent.requestDisallowInterceptTouchEvent(disallow);
    }

    private void turn(double steps) {
        wheel.setPosition(steps);
        grid.setRotation((float) (wheel.angle(0) % (2 * Math.PI)));
        bind();
        icon.invalidate();
    }

    private void settle(double target) {
        if (!ValueAnimator.areAnimatorsEnabled() || !icon.isShown() || target == wheel.position()) {
            turn(target);
            return;
        }
        ValueAnimator animator = ValueAnimator.ofFloat((float) wheel.position(), (float) target);
        coast = animator;
        animator.setDuration(wheel.duration(target));
        animator.setInterpolator(new DecelerateInterpolator(1.5f));
        animator.addUpdateListener(value -> turn((float) value.getAnimatedValue()));
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (coast == animation) coast = null;
            }
        });
        animator.start();
    }

    private void stop() {
        if (coast != null) coast.cancel();
        coast = null;
    }

    public void release() {
        if (tracking) {
            disallow(false);
            tracking = false;
            double nearest = wheel.release(false);
            if (wheel.dragged()) turn(nearest);
        }
        pressed = -1;
        braking = false;
    }

    public void dispose() {
        icon.removeOnAttachStateChangeListener(this);
        onViewDetachedFromWindow(icon);
    }

    @Override public void onViewDetachedFromWindow(View view) {
        stop();
        release();
        for (Slot slot : slots) slot.clear();
    }

    @Override public void onViewAttachedToWindow(View view) {
        turn(Math.round(wheel.position()));
    }
}
