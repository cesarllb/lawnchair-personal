package app.lawnchair.personal;

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.content.SharedPreferences;
import android.content.pm.LauncherApps;
import android.view.View;
import app.lawnchair.hotseat.DockWidgets;
import com.android.launcher3.Launcher;
import com.android.launcher3.model.data.WorkspaceItemInfo;

/** Reuse the selected widget. Never allocate, replace or release its ID here. */
final class WidgetBinding {
    final Launcher home;
    final View source;
    final String key;
    final int id;
    final AppWidgetHost host;
    final AppWidgetProviderInfo provider;
    final AppWidgetHostView view;
    final WidgetFrame frame;
    private final WorkspaceItemInfo item;
    private final SharedPreferences prefs;
    private final FolderTheme theme;
    private final Runnable report = this::report;
    private boolean listening, editing;
    private int reportedWidth, reportedHeight;
    private String saved;

    WidgetBinding(Launcher home, View source, String key, int id, FolderTheme theme) {
        this.home = home;
        this.source = source;
        this.key = key;
        this.id = id;
        this.theme = theme;
        item = (WorkspaceItemInfo) source.getTag();
        prefs = DockWidgets.INSTANCE.prefs(home);
        provider = DockWidgets.INSTANCE.info(home, key);
        boolean swipe = key.startsWith("peek_v4:icon:");
        host = new AppWidgetHost(home, swipe ? SwipeWidget.PEEK_HOST : QuickWidgetGroup.TAP_HOST);
        if (!current()) throw new IllegalStateException("Widget unavailable");
        view = host.createView(home, id, provider);
        view.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot) schedule();
        });
        // The edit handles set the minimum frame. FolderShelf.Fit measures
        // the real child at its provider minimum and scales uniformly inside.
        frame = new WidgetFrame(id, theme.density, theme.dp(168), theme.dp(88),
                theme.dp(QuickWidgetGroup.heightDp(provider, theme.density, 0)));
        try { saved = prefs.getString(WidgetFrame.PREFIX + key, null); }
        catch (ClassCastException corrupt) { saved = null; }
        restore();
    }

    boolean current() {
        try {
            if (id <= 0 || source.getTag() != item || !source.isAttachedToWindow()
                    || home.isFinishing() || home.isDestroyed() || home.isWorkspaceLocked()
                    || provider == null || provider.provider == null || prefs.getInt(key, 0) != id) return false;
            String app = AppDoubleTap.key(source);
            if (app == null) return false;
            if (key.startsWith("peek_v4:icon:")) {
                if (!SwipeWidget.supported(item) || !key.equals(SwipeWidget.slot(item))) return false;
            } else if ((!key.equals(app) && !key.equals(HoldPreview.slot(app)))
                    || AppDoubleTap.action(source, key) != id) return false;
            LauncherApps apps = home.getSystemService(LauncherApps.class);
            if (apps == null || !QuickSystem.active(home, apps, item.user)
                    || !QuickSystem.active(home, apps, provider.getProfile())) return false;
            AppWidgetProviderInfo latest = DockWidgets.INSTANCE.info(home, key);
            if (latest == null || !provider.provider.equals(latest.provider)
                    || !provider.getProfile().equals(latest.getProfile())) return false;
            for (int owned : host.getAppWidgetIds()) if (owned == id) return true;
        } catch (RuntimeException gone) {
            // A user may have paused the profile or removed the provider.
        }
        return false;
    }

    void start() {
        if (listening) return;
        listening = true;
        try { host.startListening(); }
        catch (RuntimeException unavailable) { stop(); throw unavailable; }
        schedule();
    }

    void stop() {
        view.removeCallbacks(report);
        if (!listening) return;
        listening = false;
        try { host.stopListening(); } catch (RuntimeException ignored) {}
    }

    void editing(boolean value) {
        editing = value;
        schedule();
    }

    void restore() { frame.restore(saved); }

    boolean save() {
        if (!current() || !QuickShortcuts.editable(source, true)) return false;
        String next = frame.encode();
        SharedPreferences.Editor editor = prefs.edit();
        if (next == null) editor.remove(WidgetFrame.PREFIX + key);
        else editor.putString(WidgetFrame.PREFIX + key, next);
        editor.apply();
        saved = next;
        return true;
    }

    // Never notify on a drag or a cancelled draft. Post after the final layout,
    // including the real height cap of a held preview in a small window.
    private void schedule() {
        view.removeCallbacks(report);
        if (listening && !editing && view.isAttachedToWindow()) view.postDelayed(report, 80);
    }

    private void report() {
        int w = view.getWidth(), h = view.getHeight();
        if (!listening || editing || !view.isAttachedToWindow() || w <= 0 || h <= 0
                || (w == reportedWidth && h == reportedHeight) || !current()) return;
        reportedWidth = w;
        reportedHeight = h;
        QuickWidgets.updateSize(view, theme);
    }
}
