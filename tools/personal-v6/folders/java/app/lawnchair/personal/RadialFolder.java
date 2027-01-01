package app.lawnchair.personal;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Application;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityManager;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.PopupWindow;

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
    private final float density;
    private boolean positioned;

    public static boolean tryOpen(FolderIcon icon) {
        if (!FolderLook.circular(icon.mInfo) || !icon.isAttachedToWindow()) return false;
        Launcher launcher = Launcher.getLauncher(icon.getContext());
        if (launcher == null || launcher.isDestroyed() || launcher.isFinishing()) return false;
        AccessibilityManager manager = launcher.getSystemService(AccessibilityManager.class);
        if (manager != null && manager.isTouchExplorationEnabled()) return false;
        ArrayList<WorkspaceItemInfo> shortcuts = new ArrayList<>(OrbitLayout.LIMIT);
        for (ItemInfo item : icon.mInfo.getContents()) {
            // Pairs and widgets have their own launch and drag logic in Folder.
            if (item instanceof WorkspaceItemInfo) shortcuts.add((WorkspaceItemInfo) item);
            if (shortcuts.size() == OrbitLayout.LIMIT) break;
        }
        Rect frame = new Rect();
        icon.getWindowVisibleDisplayFrame(frame);
        float density = icon.getResources().getDisplayMetrics().density;
        if (OrbitLayout.fit(shortcuts.size(), density, frame.width(), frame.height(), 0, 0) == null) {
            return false;
        }
        RadialFolder layer = new RadialFolder(launcher, icon, shortcuts, density);
        try {
            layer.window.showAtLocation(icon, Gravity.NO_GRAVITY, 0, 0);
        } catch (WindowManager.BadTokenException gone) {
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
        window = new PopupWindow(this, LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, true);
        window.setBackgroundDrawable(new ColorDrawable(0x490a0819));
        window.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);
        window.setAnimationStyle(0);
        window.setOnDismissListener(() -> {
            icon.removeOnAttachStateChangeListener(this);
            launcher.getApplication().unregisterActivityLifecycleCallbacks(this);
            for (int i = 0; i < getChildCount(); i++) getChildAt(i).animate().cancel();
        });
        setOnClickListener(v -> window.dismiss());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setClipChildren(false);

        View plate = new View(launcher);
        GradientDrawable glass = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xa34a3d59, 0xc5201c33});
        glass.setShape(GradientDrawable.OVAL);
        glass.setStroke(Math.max(1, Math.round(density * .6f)), 0x36ffffff);
        plate.setBackground(glass);
        addView(plate);
        for (WorkspaceItemInfo item : shortcuts) {
            ImageView app = new ImageView(launcher);
            app.setContentDescription(item.contentDescription != null ? item.contentDescription : item.title);
            app.setImageDrawable(item.newIcon(launcher));
            app.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int padding = Math.round(density * 4);
            app.setPadding(padding, padding, padding, padding);
            app.setFocusable(true);
            app.setOnClickListener(v -> {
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

    private boolean current() {
        Folder folder = icon.getFolder();
        return icon.mInfo == info && icon.isAttachedToWindow() && !launcher.isDestroyed()
                && !launcher.isFinishing() && folder != null && !folder.isDestroyed() && !folder.isOpen()
                && launcher.getWorkspace() != null && launcher.getWorkspace().isFinishedSwitchingState();
    }

    private void openFullFolder() {
        if (!window.isShowing()) return;
        window.dismiss();
        if (current()) icon.getFolder().animateOpen();
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        if (!changed && positioned) return;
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
        OrbitLayout ring = OrbitLayout.fit(n, density, bounds.width(), bounds.height(),
                x - bounds.left, y - bounds.top);
        if (ring == null) {
            post(this::openFullFolder);
            return;
        }
        boolean animate = !positioned && ValueAnimator.areAnimatorsEnabled();
        positioned = true;
        for (int i = -1; i <= n; i++) {
            View child = getChildAt(i + 1);
            int index = i < 0 ? n : i;
            int side = i < 0 ? ring.extent * 2 : ring.size;
            int cx = bounds.left + ring.left[index] + ring.size / 2;
            int cy = bounds.top + ring.top[index] + ring.size / 2;
            int spec = MeasureSpec.makeMeasureSpec(side, MeasureSpec.EXACTLY);
            child.measure(spec, spec);
            child.layout(cx - side / 2, cy - side / 2, cx - side / 2 + side, cy - side / 2 + side);
            if (animate) {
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

    @Override public void onViewDetachedFromWindow(View v) { window.dismiss(); }
    @Override public void onActivityPaused(Activity a) { if (a == launcher) window.dismiss(); }
    @Override public void onActivityDestroyed(Activity a) { if (a == launcher) window.dismiss(); }
    @Override public void onViewAttachedToWindow(View v) {}
    @Override public void onActivityCreated(Activity a, Bundle b) {}
    @Override public void onActivityStarted(Activity a) {}
    @Override public void onActivityResumed(Activity a) {}
    @Override public void onActivityStopped(Activity a) {}
    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
}
