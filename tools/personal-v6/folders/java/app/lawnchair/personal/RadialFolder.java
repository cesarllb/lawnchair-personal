package app.lawnchair.personal;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Application;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.PopupWindow;

import app.lawnchair.studio.Decor;
import app.lawnchair.studio.Kind;
import app.lawnchair.studio.Motion;
import app.lawnchair.studio.Ornament;
import app.lawnchair.studio.StudioRuntime;
import app.lawnchair.studio.StudioStore;
import app.lawnchair.studio.Target;
import com.android.launcher3.Launcher;
import com.android.launcher3.folder.Folder;
import com.android.launcher3.folder.FolderIcon;
import com.android.launcher3.model.data.FolderInfo;
import com.android.launcher3.model.data.ItemInfo;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import com.android.launcher3.touch.ItemClickHandler;

import java.util.ArrayList;

/** A temporary shortcut layer. The center always opens the real, editable folder. */
public final class RadialFolder extends ViewGroup implements View.OnAttachStateChangeListener,
        Application.ActivityLifecycleCallbacks {
    private final Launcher launcher;
    private final FolderIcon icon;
    private final FolderInfo info;
    private final PopupWindow window;
    private final ColorDrawable scrim = new ColorDrawable(0x490a0819);
    private final float density;
    private final ArrayList<WorkspaceItemInfo> shortcuts;
    private final OrbitWheel wheel;
    private final WheelPlate artwork;
    private final WorkspaceItemInfo[] visible;
    private final FolderIcons[] loaders;
    private final int slop;
    private OrbitLayout ring;
    private ValueAnimator coast, exit;
    private boolean immediate;
    private int centerX, centerY;
    private int pressed = -1;
    private boolean rotating, cancelled, entering;

    public static boolean tryOpen(FolderIcon icon) {
        if (!FolderLook.circular(icon.mInfo) || !icon.isAttachedToWindow()) return false;
        if (NestedFolders.containsFolder(icon.mInfo)) return false;
        Launcher launcher = Launcher.getLauncher(icon.getContext());
        if (launcher == null || launcher.isDestroyed() || launcher.isFinishing()) return false;
        AccessibilityManager manager = launcher.getSystemService(AccessibilityManager.class);
        if (manager != null && manager.isTouchExplorationEnabled()) return false;
        ArrayList<WorkspaceItemInfo> shortcuts = new ArrayList<>(OrbitLayout.LIMIT);
        for (ItemInfo item : icon.mInfo.getContents()) {
            // Pairs and widgets have their own launch and drag logic in Folder.
            if (item instanceof WorkspaceItemInfo) shortcuts.add((WorkspaceItemInfo) item);
        }
        Rect frame = new Rect();
        icon.getWindowVisibleDisplayFrame(frame);
        float density = icon.getResources().getDisplayMetrics().density;
        if (OrbitLayout.fit(Math.min(shortcuts.size(), OrbitLayout.LIMIT), density,
                frame.width(), frame.height(), 0, 0) == null) {
            return false;
        }
        RadialFolder layer = new RadialFolder(launcher, icon, shortcuts, density);
        try {
            layer.window.showAtLocation(icon, Gravity.NO_GRAVITY, 0, 0);
        } catch (WindowManager.BadTokenException gone) {
            layer.clearIcons();
            return false;
        }
        launcher.getApplication().registerActivityLifecycleCallbacks(layer);
        icon.addOnAttachStateChangeListener(layer);
        return true;
    }

    private RadialFolder(Launcher launcher, FolderIcon icon,
            ArrayList<WorkspaceItemInfo> shortcuts, float density) {
        super(launcher);
        this.launcher = launcher;
        this.icon = icon;
        this.info = icon.mInfo;
        this.density = density;
        this.shortcuts = shortcuts;
        wheel = new OrbitWheel(shortcuts.size());
        visible = new WorkspaceItemInfo[wheel.slots];
        loaders = new FolderIcons[wheel.slots];
        slop = ViewConfiguration.get(launcher).getScaledTouchSlop();
        window = new PopupWindow(this, LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, true) {
            @Override public void dismiss() {
                // Android's Back handler and tapping the scrim share the exit.
                if (immediate || !returnToIcon()) super.dismiss();
            }
        };
        window.setBackgroundDrawable(scrim);
        window.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);
        window.setAnimationStyle(0);
        Decor decor = StudioStore.INSTANCE.decor(launcher, info.id, Kind.FOLDER);
        if (decor != null && (decor.getType() == Ornament.NONE || decor.getIntensity() <= 0)) decor = null;
        artwork = new WheelPlate(launcher, decor);
        window.setOnDismissListener(() -> {
            ValueAnimator pending = exit;
            exit = null;
            if (pending != null) pending.cancel();
            clearIcons();
            artwork.stop();
            stopMotion();
            icon.removeOnAttachStateChangeListener(this);
            launcher.getApplication().unregisterActivityLifecycleCallbacks(this);
            for (int i = 0; i < getChildCount(); i++) getChildAt(i).animate().cancel();
        });
        setOnClickListener(v -> window.dismiss());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setClipChildren(false);

        addView(artwork);
        for (int i = 0; i < wheel.slots; i++) {
            final int view = i;
            ImageView app = new ImageView(launcher);
            loaders[i] = new FolderIcons();
            bind(app, view, shortcuts.get(i));
            app.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int padding = Math.round(density * 4);
            app.setPadding(padding, padding, padding, padding);
            app.setFocusable(true);
            app.setOnClickListener(v -> {
                if (!window.isShowing() || exit != null) return;
                WorkspaceItemInfo item = visible[view];
                immediate = true;
                window.dismiss();
                if (current() && info.getContents().contains(item)) {
                    // Same source view and disabled/profile checks as the expanded grid.
                    ItemClickHandler.onClickAppShortcut(icon, item, launcher);
                }
            });
            addView(app);
        }
        View center = new Center(launcher);
        boolean es = "es".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
        center.setContentDescription(es ? "Abrir carpeta completa" : "Open full folder");
        center.setOnClickListener(v -> openFullFolder());
        center.setFocusable(true);
        addView(center);
    }

    private void bind(ImageView app, int view, WorkspaceItemInfo item) {
        visible[view] = item;
        loaders[view].bind(launcher, item, drawable -> {
            app.setContentDescription(item.contentDescription != null ? item.contentDescription : item.title);
            app.setImageDrawable(drawable);
        });
    }

    private void clearIcons() {
        for (FolderIcons loader : loaders) loader.clear();
    }

    private boolean current() {
        Folder folder = icon.getFolder();
        return icon.mInfo == info && icon.isAttachedToWindow() && !launcher.isDestroyed()
                && !launcher.isFinishing() && folder != null && !folder.isDestroyed() && !folder.isOpen()
                && launcher.getWorkspace() != null && launcher.getWorkspace().isFinishedSwitchingState();
    }

    private void openFullFolder() {
        if (!window.isShowing() || exit != null) return;
        immediate = true;
        window.dismiss();
        if (current()) icon.getFolder().animateOpen();
    }

    // Transform the entire wheel from its current position. Never snap a
    // spinning ring back to its first page, even when Back interrupts entry.
    private boolean returnToIcon() {
        if (exit != null) return true;
        if (!window.isShowing() || ring == null || !isAttachedToWindow() || !current()
                || !ValueAnimator.areAnimatorsEnabled()) return false;
        entering = false;
        stopMotion();
        artwork.stop();
        for (int i = 0; i < getChildCount(); ++i) getChildAt(i).animate().cancel();
        Rect plate = new Rect();
        icon.getStudioBounds(plate);
        int[] point = new int[2];
        getLocationOnScreen(point);
        int left = point[0], top = point[1];
        icon.getLocationOnScreen(point);
        float dx = point[0] - left + (plate.isEmpty() ? icon.getWidth() / 2f : plate.exactCenterX()) - centerX;
        float dy = point[1] - top + (plate.isEmpty() ? icon.getHeight() / 2f : plate.exactCenterY()) - centerY;
        float size = Math.min(plate.width(), plate.height()) / (2f * ring.extent);
        float endScale = Math.max(.16f, Math.min(.85f, size));
        setPivotX(centerX);
        setPivotY(centerY);
        exit = ValueAnimator.ofFloat(0, 1);
        exit.setDuration(185);
        exit.setInterpolator(new DecelerateInterpolator(1.2f));
        exit.addUpdateListener(a -> {
            float progress = a.getAnimatedFraction();
            setTranslationX(dx * progress);
            setTranslationY(dy * progress);
            setScaleX(1 - (1 - endScale) * progress);
            setScaleY(1 - (1 - endScale) * progress);
            setAlpha(1 - progress * progress);
            scrim.setAlpha(Math.round(0x49 * (1 - progress)));
        });
        exit.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (exit != animation) return;
                exit = null;
                finishNow();
            }
        });
        exit.start();
        return true;
    }

    private void finishNow() {
        immediate = true;
        window.dismiss();
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        if (exit != null) return;
        if (!changed && ring != null) return;
        Rect bounds = new Rect();
        icon.getWindowVisibleDisplayFrame(bounds);
        int[] point = new int[2];
        getLocationOnScreen(point);
        bounds.offset(-point[0], -point[1]);
        if (!bounds.intersect(0, 0, r - l, b - t)) {
            post(this::openFullFolder);
            return;
        }
        int originX = point[0], originY = point[1];
        icon.getLocationOnScreen(point);
        int x = point[0] - originX + icon.getWidth() / 2;
        int y = point[1] - originY + icon.getHeight() / 2;
        int n = getChildCount() - 2;
        boolean first = ring == null;
        if (!first) stopMotion();
        ring = OrbitLayout.fit(n, density, bounds.width(), bounds.height(),
                x - bounds.left, y - bounds.top);
        if (ring == null) {
            post(this::openFullFolder);
            return;
        }
        centerX = bounds.left + ring.left[n] + ring.size / 2;
        centerY = bounds.top + ring.top[n] + ring.size / 2;
        entering = first && ValueAnimator.areAnimatorsEnabled();
        for (int i = -1; i <= n; i++) {
            View child = getChildAt(i + 1);
            int index = i < 0 ? n : i;
            int side = i < 0 ? ring.extent * 2 : ring.size;
            int cx = bounds.left + ring.left[index] + ring.size / 2;
            int cy = bounds.top + ring.top[index] + ring.size / 2;
            int spec = MeasureSpec.makeMeasureSpec(side, MeasureSpec.EXACTLY);
            child.measure(spec, spec);
            child.layout(cx - side / 2, cy - side / 2, cx - side / 2 + side, cy - side / 2 + side);
            if (entering) {
                child.setTranslationX(x - cx);
                child.setTranslationY(y - cy);
                child.setScaleX(.28f);
                child.setScaleY(.28f);
                child.setAlpha(0f);
                child.animate().translationX(0).translationY(0).scaleX(1).scaleY(1).alpha(1)
                        .setDuration(255).setStartDelay(i < 0 || i == n ? 0 : 12L * i)
                        .setInterpolator(new OvershootInterpolator(.72f)).start();
            }
        }
        if (!first) drawWheel(Math.round(wheel.position()));
    }

    // During entry Android animates the same properties as the wheel. Finish
    // that transition before taking control so the icons never fight the drag.
    private void finishEntry() {
        if (!entering) return;
        entering = false;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            child.animate().cancel();
            child.setTranslationX(0);
            child.setTranslationY(0);
            child.setScaleX(1);
            child.setScaleY(1);
            child.setAlpha(1);
        }
    }

    private void drawWheel(double position) {
        wheel.setPosition(position);
        artwork.turned();
        for (int i = 0; i < wheel.slots; i++) {
            ImageView app = (ImageView) getChildAt(i + 1);
            WorkspaceItemInfo item = shortcuts.get(wheel.item(i));
            if (visible[i] != item) bind(app, i, item);
            double angle = wheel.angle(i);
            app.setTranslationX((float) (ring.radius * Math.sin(angle)) + ring.left[wheel.slots] - ring.left[i]);
            app.setTranslationY((float) (-ring.radius * Math.cos(angle)) + ring.top[wheel.slots] - ring.top[i]);
            app.setAlpha(wheel.opacity(i));
        }
    }

    // On narrow displays the corners of neighbouring square targets can meet
    // mid-turn. Use the closest icon so a touch has exactly one destination.
    private int hit(float x, float y) {
        int nearest = -1;
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < wheel.slots; i++) {
            double angle = wheel.angle(i);
            double dx = x - ring.radius * Math.sin(angle);
            double dy = y + ring.radius * Math.cos(angle);
            double distance = dx * dx + dy * dy;
            if (Math.max(Math.abs(dx), Math.abs(dy)) <= ring.size * .5 && distance < best) {
                best = distance;
                nearest = i;
            }
        }
        return nearest;
    }

    private void unpress() {
        if (pressed < 0) return;
        View app = getChildAt(pressed + 1);
        app.setScaleX(1);
        app.setScaleY(1);
        pressed = -1;
    }

    private void stopMotion() {
        if (coast != null) coast.cancel();
        finishEntry();
        unpress();
        if (rotating) cancelled = true;
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (exit != null) return true;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            rotating = false;
            if (ring == null) return super.dispatchTouchEvent(event);
            // The center can travel far from the anchor near a screen edge.
            // Resolve every hit against the same final geometry, including the scrim.
            finishEntry();
            float x = event.getX() - centerX;
            float y = event.getY() - centerY;
            double distance = Math.hypot(x, y);
            // Let Android continue to handle the center, scrim, focus and Back.
            if (Math.max(Math.abs(x), Math.abs(y)) <= ring.size * .5 ||
                    Math.abs(distance - ring.radius) > ring.size * .74) {
                return super.dispatchTouchEvent(event);
            }
            boolean braking = coast != null && coast.isRunning();
            stopMotion();
            rotating = true;
            cancelled = false;
            wheel.begin(x, y, event.getEventTime());
            // A touch that brakes an active fling must not also launch an app.
            pressed = braking ? -1 : hit(x, y);
            if (pressed >= 0) {
                View app = getChildAt(pressed + 1);
                app.setScaleX(.92f);
                app.setScaleY(.92f);
            }
            return true;
        }
        if (!rotating) return super.dispatchTouchEvent(event);
        if (action == MotionEvent.ACTION_CANCEL || event.getPointerCount() > 1) {
            cancelled = true;
            unpress();
        }
        if (!cancelled && (action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP)) {
            for (int i = 0; i < event.getHistorySize(); i++) {
                wheel.move(event.getHistoricalX(i) - centerX, event.getHistoricalY(i) - centerY,
                        event.getHistoricalEventTime(i), slop, ring.radius);
            }
            wheel.move(event.getX() - centerX, event.getY() - centerY, event.getEventTime(), slop, ring.radius);
            if (wheel.dragged()) {
                unpress();
                drawWheel(wheel.position());
            }
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            rotating = false;
            int tapped = pressed;
            unpress();
            double target = wheel.release(!cancelled && ValueAnimator.areAnimatorsEnabled());
            if (tapped >= 0 && !cancelled) getChildAt(tapped + 1).performClick();
            else settle(target);
        }
        return true;
    }

    private void settle(double target) {
        if (!window.isShowing() || ring == null) return;
        double start = wheel.position();
        if (Math.abs(target - start) < .001 || !ValueAnimator.areAnimatorsEnabled()) {
            drawWheel(target);
            return;
        }
        coast = ValueAnimator.ofFloat(0f, 1f);
        coast.setDuration(wheel.duration(target));
        coast.setInterpolator(new DecelerateInterpolator(1.5f));
        coast.addUpdateListener(animator -> drawWheel(start + (target - start) * animator.getAnimatedFraction()));
        coast.start();
    }

    /** Draw inside the existing plate, beneath all touch targets. The plate
     * already shares the wheel's entry transform, clipping and size changes. */
    private final class WheelPlate extends View implements Runnable {
        private final RectF bounds = new RectF();
        private final FolderGlass glass;
        private final WheelBand band = new WheelBand();
        private final Decor decor;
        private final int baseColor;
        private final Motion motion;
        private final PowerManager power;
        private boolean pending;
        private long last, lastTurn;
        private float seconds, rotation;

        WheelPlate(Launcher context, Decor decor) {
            super(context);
            glass = new FolderGlass(context);
            this.decor = decor;
            int color = decor == null ? 0 : decor.getColor();
            Target target = decor != null && color == 0 ? StudioRuntime.INSTANCE.target(icon) : null;
            baseColor = target == null ? color : target.getColor();
            motion = decor != null && decor.getAnimate() ? StudioStore.INSTANCE.design(context).getMotion() : Motion.STATIC;
            power = motion == Motion.STATIC ? null : context.getSystemService(PowerManager.class);
            lastTurn = SystemClock.uptimeMillis();
        }

        void turned() {
            if (motion == Motion.STATIC) return;
            lastTurn = SystemClock.uptimeMillis();
            if (moving()) invalidate();
        }

        private boolean moving() {
            // Match Studio's 1.25 s interactive window after opening or turning.
            return exit == null && motion != Motion.STATIC
                    && (motion == Motion.DYNAMIC || SystemClock.uptimeMillis() - lastTurn <= 1250)
                    && window.isShowing() && isAttachedToWindow() && isShown()
                    && getWindowVisibility() == VISIBLE && hasWindowFocus()
                    && ValueAnimator.areAnimatorsEnabled() && (power == null || !power.isPowerSaveMode());
        }

        @Override protected void onDraw(Canvas canvas) {
            if (!window.isShowing() || ring == null || getWidth() <= 0 || getHeight() <= 0) return;
            glass.draw(icon, this, canvas);
            // Allow even square icons to pass diagonally on compact screens.
            float iconHalf = ring.size * .5f - Math.round(density * 4);
            band.draw(canvas, getWidth() * .5f, getHeight() * .5f,
                    ring.size * (21f / 48f), ring.radius - (float) Math.sqrt(2) * iconHalf);
            if (decor == null) return;
            bounds.set(0, 0, getWidth(), getHeight());
            if (moving()) {
                long now = SystemClock.uptimeMillis();
                if (last != 0) seconds += Math.min(100L, now - last) * .001f;
                last = now;
                rotation = (float) wheel.angle(0);
                // The finger and inertia drive their own updates. While idle
                // request at most 30 fps and never queue more than one frame.
                if (!pending) {
                    pending = true;
                    postOnAnimationDelayed(this, 34);
                }
            } else {
                stop();
            }
            FolderArt.draw(canvas, bounds, FolderArt.WHEEL, baseColor, decor, seconds, rotation);
        }

        @Override public void run() {
            pending = false;
            if (moving()) invalidate();
            else last = 0;
        }

        void stop() {
            if (pending) removeCallbacks(this);
            pending = false;
            last = 0;
        }

        @Override public void onWindowFocusChanged(boolean focused) {
            super.onWindowFocusChanged(focused);
            if (!focused) stop();
            else if (motion != Motion.STATIC) invalidate();
        }

        @Override protected void onDetachedFromWindow() {
            stop();
            super.onDetachedFromWindow();
        }
    }

    private static final class Center extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Center(Launcher launcher) { super(launcher); }

        @Override protected void onDraw(Canvas canvas) {
            float scale = getWidth() / 48f;
            canvas.save();
            canvas.scale(scale, scale);
            paint.setColor(isPressed() || isFocused() ? 0xffffffff : 0xffffe6d5);
            canvas.drawCircle(24, 24, 21, paint);
            paint.setColor(0xffa95443);
            canvas.drawRoundRect(12, 15, 24, 26, 3, 3, paint);
            canvas.drawRoundRect(12, 18, 36, 33, 3, 3, paint);
            paint.setColor(0xffd17452);
            canvas.drawRoundRect(12, 21, 36, 33, 3, 3, paint);
            canvas.restore();
        }
    }

    @Override public void onViewDetachedFromWindow(View v) { finishNow(); }
    @Override public void onActivityPaused(Activity a) { if (a == launcher) finishNow(); }
    @Override public void onActivityDestroyed(Activity a) { if (a == launcher) finishNow(); }
    @Override public void onViewAttachedToWindow(View v) {}
    @Override public void onActivityCreated(Activity a, Bundle b) {}
    @Override public void onActivityStarted(Activity a) {}
    @Override public void onActivityResumed(Activity a) {}
    @Override public void onActivityStopped(Activity a) {}
    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
}
