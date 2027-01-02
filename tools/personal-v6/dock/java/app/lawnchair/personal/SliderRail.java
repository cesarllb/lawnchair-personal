package app.lawnchair.personal;

import android.content.SharedPreferences;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.graphics.Rect;
import android.os.UserHandle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import com.android.launcher3.AbstractFloatingView;
import com.android.launcher3.Insettable;
import com.android.launcher3.Launcher;
import com.android.launcher3.LauncherState;
import com.android.launcher3.statemanager.StateManager;
import java.util.List;

/** A single native scroll viewport, in the launcher's own window. No overlay permission. */
public final class SliderRail extends ViewGroup implements Insettable,
        SharedPreferences.OnSharedPreferenceChangeListener, ViewTreeObserver.OnPreDrawListener {
    private final Launcher home;
    private final SharedPreferences prefs;
    private final Rect insets = new Rect();
    private final int[] dockXY = new int[2], origin = new int[2];
    private SliderConfig config;
    private FolderTheme theme;
    private ViewGroup viewport;
    private LinearLayout strip;
    private LauncherApps apps;

    public static void install(Launcher home) {
        home.getDragLayer().addView(new SliderRail(home), LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
    }

    private SliderRail(Launcher launcher) {
        super(launcher);
        home = launcher;
        prefs = QuickShortcuts.prefs(home);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setVisibility(GONE);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        prefs.registerOnSharedPreferenceChangeListener(this);
        reload();
    }

    @Override protected void onDetachedFromWindow() {
        prefs.unregisterOnSharedPreferenceChangeListener(this);
        getViewTreeObserver().removeOnPreDrawListener(this);
        stopWatching();
        super.onDetachedFromWindow();
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        if (key == null || SliderConfig.KEY.equals(key)) reload();
    }

    private void reload() {
        stopWatching();
        getViewTreeObserver().removeOnPreDrawListener(this);
        removeAllViews();
        viewport = strip = null;
        config = SliderConfig.load(home);
        setVisibility(config.enabled ? VISIBLE : GONE);
        if (!config.enabled) return;
        theme = new FolderTheme(home);
        boolean vertical = config.edge == SliderConfig.LEFT || config.edge == SliderConfig.RIGHT;
        if (vertical) {
            ScrollView scroll = new ScrollView(home);
            scroll.setFillViewport(true);
            viewport = scroll;
        } else {
            HorizontalScrollView scroll = new HorizontalScrollView(home);
            scroll.setFillViewport(true);
            viewport = scroll;
        }
        viewport.setVerticalScrollBarEnabled(false);
        viewport.setHorizontalScrollBarEnabled(false);
        viewport.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        viewport.setBackground(theme.box((theme.surface & 0xffffff) | 0xe6000000, 28));
        viewport.setClipToOutline(true);
        strip = new LinearLayout(home);
        strip.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        strip.setGravity(Gravity.CENTER);
        strip.setOnLongClickListener(this::edit);
        viewport.addView(strip, vertical ? LayoutParams.MATCH_PARENT : LayoutParams.WRAP_CONTENT,
                vertical ? LayoutParams.WRAP_CONTENT : LayoutParams.MATCH_PARENT);
        addView(viewport);
        int size = theme.dp(52), pad = theme.dp(7);
        for (QuickAction action : config.items) {
            ImageButton icon = new ImageButton(home);
            icon.setScaleType(ImageButton.ScaleType.FIT_CENTER);
            icon.setPadding(pad, pad, pad, pad);
            icon.setBackground(theme.touch(0, 26));
            icon.setOnClickListener(v -> QuickShortcuts.launch(v, action));
            icon.setOnLongClickListener(this::edit);
            strip.addView(icon, size, size);
        }
        for (int i = 0; i < config.items.size(); i++) resolve(i);
        apps = home.getSystemService(LauncherApps.class);
        if (apps != null) {
            try {
                apps.registerCallback(changes);
            } catch (SecurityException denied) {
                apps = null;
            }
        }
        getViewTreeObserver().addOnPreDrawListener(this);
    }

    private boolean edit(View ignored) {
        SliderEditor.show(this, true);
        return true;
    }

    // Keep the scroll position and resolved icons on return from an app. Android delivers
    // package and shortcut changes to this callback on the same thread as registration.
    private final LauncherApps.Callback changes = new LauncherApps.Callback() {
        @Override public void onPackageRemoved(String pkg, UserHandle user) { refresh(pkg, false); }
        @Override public void onPackageAdded(String pkg, UserHandle user) { refresh(pkg, false); }
        @Override public void onPackageChanged(String pkg, UserHandle user) { refresh(pkg, false); }
        @Override public void onPackagesAvailable(String[] names, UserHandle user, boolean replacing) {
            for (String pkg : names) refresh(pkg, false);
        }
        @Override public void onPackagesUnavailable(String[] names, UserHandle user, boolean replacing) {
            for (String pkg : names) refresh(pkg, false);
        }
        @Override public void onShortcutsChanged(String pkg, List<ShortcutInfo> items, UserHandle user) {
            refresh(pkg, true);
        }
    };

    private void stopWatching() {
        if (apps == null) return;
        apps.unregisterCallback(changes);
        apps = null;
    }

    private void refresh(String pkg, boolean shortcutsOnly) {
        if (strip == null || !isAttachedToWindow()) return;
        for (int i = 0; i < config.items.size(); i++) {
            QuickAction action = config.items.get(i);
            if (action.kind == QuickAction.Kind.SHORTCUT ? pkg.equals(action.packageName)
                    : !shortcutsOnly && action.component.startsWith(pkg + "/")) resolve(i);
        }
    }

    private void resolve(int index) {
        ImageButton button = (ImageButton) strip.getChildAt(index);
        QuickAction action = config.items.get(index);
        Object token = new Object();
        button.setTag(token);
        button.setContentDescription(action.kind.label(QuickShortcuts.es(home)) + " " + (index + 1));
        button.setImageDrawable(theme.symbol(FolderTheme.WIDE, theme.quiet, 28));
        QuickShortcuts.resolve(this, action, (name, icon) -> {
            if (button.getTag() != token || !button.isAttachedToWindow()) return;
            if (name != null) button.setContentDescription(name);
            if (icon != null) button.setImageDrawable(icon);
        });
    }

    // Observe existing frames only while enabled. Do not poll or schedule wallpaper redraws.
    @Override public boolean onPreDraw() {
        if (viewport != null) {
            StateManager states = home.getStateManager();
            boolean visible = states.getState() == LauncherState.NORMAL && !states.isInTransition()
                    && !home.getDragController().isDragging() && AbstractFloatingView.getTopOpenView(home) == null;
            viewport.setVisibility(visible ? VISIBLE : INVISIBLE);
        }
        return true;
    }

    @Override public void setInsets(Rect rect) {
        if (!insets.equals(rect)) {
            insets.set(rect);
            requestLayout();
        }
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), MeasureSpec.getSize(heightSpec));
    }

    @Override protected void onLayout(boolean changed, int x, int y, int r, int b) {
        if (viewport == null) return;
        int left = insets.left, top = insets.top;
        int right = r - x - insets.right, bottom = b - y - insets.bottom;
        // The hotseat is another child of the drag layer. Its final bounds are known at layout.
        View dock = home.getHotseat();
        if (config.avoidDock && dock != null && dock.getVisibility() == VISIBLE
                && dock.getWidth() > 0 && dock.getHeight() > 0) {
            dock.getLocationInWindow(dockXY);
            getLocationInWindow(origin);
            int dx = dockXY[0] - origin[0], dy = dockXY[1] - origin[1];
            if (dock.getHeight() < dock.getWidth()) {
                bottom = Math.min(bottom, dy);
            } else if (dx < getWidth() / 2) {
                left = Math.max(left, dx + dock.getWidth());
            } else {
                right = Math.min(right, dx);
            }
        }
        SliderBounds area = SliderBounds.place(config.edge, config.length, config.position,
                left, top, right, bottom, theme.dp(56), theme.dp(104));
        if (area == null) {
            viewport.layout(0, 0, 0, 0);
            return;
        }
        viewport.measure(MeasureSpec.makeMeasureSpec(area.right - area.left, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(area.bottom - area.top, MeasureSpec.EXACTLY));
        viewport.layout(area.left, area.top, area.right, area.bottom);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (viewport == null || viewport.getVisibility() != VISIBLE) return false;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            if (e.getX() < viewport.getLeft() || e.getX() >= viewport.getRight()
                    || e.getY() < viewport.getTop() || e.getY() >= viewport.getBottom()) return false;
            // Prevent workspace paging or the drawer gesture from stealing this scroll.
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        return super.dispatchTouchEvent(e);
    }
}
