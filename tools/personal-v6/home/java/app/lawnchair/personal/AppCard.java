package app.lawnchair.personal;

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.pm.LauncherApps;
import android.content.pm.LauncherApps.ShortcutQuery;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.graphics.drawable.Drawable;
import android.os.AsyncTask;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.UserHandle;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.android.launcher3.Launcher;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.FutureTask;

/** Read-only fallback. It never starts an activity or requests a new widget binding. */
final class AppCard {
    private final Launcher home;
    private final ComponentName target;
    private final UserHandle profile;
    private final FrameLayout panel;
    private final FolderTheme theme;
    private final boolean es;
    private final Handler main = new Handler(Looper.getMainLooper());
    private AppWidgetHost host;
    private FutureTask<Void> task;
    private volatile boolean closed;

    AppCard(Launcher home, WorkspaceItemInfo item, FrameLayout panel) {
        this.home = home;
        target = item.getTargetComponent();
        profile = item.user;
        this.panel = panel;
        theme = new FolderTheme(home);
        es = NestedFolders.es(home);
    }

    void show(int widgetId) {
        if (target == null || !Process.myUserHandle().equals(profile)) {
            render(new Data());
            return;
        }
        if (widgetId > 0 && live(widgetId)) return;
        panel.addView(line(es ? "Ficha de la app" : "App card", 16, theme.quiet), -1, -1);
        // Widget resources and shortcut queries must not block the finger-up event.
        task = new FutureTask<>(() -> {
            Data data = load();
            if (!closed) main.post(() -> {
                if (!closed && panel.isAttachedToWindow() && panel.hasWindowFocus()
                        && !home.isFinishing() && !home.isDestroyed()) render(data);
            });
            return null;
        });
        try { AsyncTask.THREAD_POOL_EXECUTOR.execute(task); }
        catch (RuntimeException busy) { render(new Data()); }
    }

    private boolean matches(AppWidgetProviderInfo info) {
        return info != null && info.provider != null && profile.equals(info.getProfile())
                && target.getPackageName().equals(info.provider.getPackageName())
                && (info.widgetCategory & AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) != 0;
    }

    // Reuse just this icon's explicitly selected double-tap widget if it belongs
    // to this same app and profile. Never allocate, rebind, resize or delete an ID.
    private boolean live(int id) {
        try {
            AppWidgetProviderInfo info = AppWidgetManager.getInstance(home).getAppWidgetInfo(id);
            if (!matches(info)) return false;
            AppWidgetHost owner = new AppWidgetHost(home, QuickWidgetGroup.TAP_HOST);
            for (int owned : owner.getAppWidgetIds()) {
                if (owned != id) continue;
                AppWidgetHostView view = owner.createView(home, id, info);
                host = owner;
                owner.startListening();
                LinearLayout body = body();
                body.addView(line(es ? "Widget en vivo" : "Live widget", 14, theme.accent), -1, -2);
                body.addView(view, new LinearLayout.LayoutParams(-1, 0, 1));
                return true;
            }
        } catch (RuntimeException unavailable) {
            stopHost();
        }
        return false;
    }

    private static final class Data {
        Drawable sample;
        final List<String> shortcuts = new ArrayList<>(3);
        String version, updated;
    }

    private Data load() {
        Data data = new Data();
        String pkg = target.getPackageName();
        try {
            AppWidgetManager manager = AppWidgetManager.getInstance(home);
            for (AppWidgetProviderInfo info : manager.getInstalledProvidersForPackage(pkg, profile)) {
                if (closed) return data;
                if (matches(info) && info.previewImage != 0) {
                    data.sample = info.loadPreviewImage(home, home.getResources().getDisplayMetrics().densityDpi);
                    if (data.sample != null) return data;
                }
            }
        } catch (RuntimeException unavailable) {
            // Provider removed, or the launcher cannot read its preview.
        }
        if (closed) return data;
        try {
            LauncherApps apps = home.getSystemService(LauncherApps.class);
            if (apps != null && apps.hasShortcutHostPermission()) {
                ShortcutQuery query = new ShortcutQuery().setPackage(pkg)
                        .setQueryFlags(ShortcutQuery.FLAG_MATCH_DYNAMIC | ShortcutQuery.FLAG_MATCH_MANIFEST);
                List<ShortcutInfo> actions = apps.getShortcuts(query, profile);
                if (actions != null) for (ShortcutInfo action : actions) {
                    if (!action.isEnabled() || !target.equals(action.getActivity())
                            || TextUtils.isEmpty(action.getShortLabel())) continue;
                    data.shortcuts.add(action.getShortLabel().toString());
                    if (data.shortcuts.size() == 3) break;
                }
            }
        } catch (RuntimeException unavailable) {
            // Default home may have changed.
        }
        if (!closed && data.shortcuts.isEmpty()) {
            try {
                PackageInfo info = home.getPackageManager().getPackageInfo(pkg, 0);
                data.version = info.versionName;
                if (info.lastUpdateTime > 0)
                    data.updated = DateFormat.getDateInstance().format(new Date(info.lastUpdateTime));
            } catch (PackageManager.NameNotFoundException | RuntimeException removed) {}
        }
        return data;
    }

    private LinearLayout body() {
        LinearLayout layout = new LinearLayout(home);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setBackgroundColor(theme.card);
        int pad = theme.dp(14);
        layout.setPadding(pad, pad, pad, pad);
        panel.addView(layout, -1, -1);
        return layout;
    }

    private TextView line(String text, int size, int color) {
        TextView label = theme.text(text, size, color, color == theme.accent);
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, theme.dp(6), 0, theme.dp(6));
        label.setMaxLines(2);
        label.setEllipsize(TextUtils.TruncateAt.END);
        return label;
    }

    private void render(Data data) {
        LinearLayout body = body();
        if (data.sample != null) {
            body.addView(line(es ? "Muestra de widget" : "Widget sample", 14, theme.accent));
            ImageView sample = new ImageView(home);
            sample.setScaleType(ImageView.ScaleType.FIT_CENTER);
            sample.setImageDrawable(data.sample);
            body.addView(sample, new LinearLayout.LayoutParams(-1, 0, 1));
        } else if (!data.shortcuts.isEmpty()) {
            body.addView(line(es ? "Accesos de la app" : "App shortcuts", 14, theme.accent));
            for (String action : data.shortcuts) body.addView(line(action, 17, theme.ink));
        } else {
            body.addView(line(es ? "Ficha de la app" : "App card", 14, theme.accent));
            if (target != null) body.addView(line(target.getPackageName(), 17, theme.ink));
            if (!TextUtils.isEmpty(data.version))
                body.addView(line((es ? "Versión " : "Version ") + data.version, 15, theme.ink));
            if (data.updated != null)
                body.addView(line((es ? "Actualizada el " : "Updated ") + data.updated, 14, theme.quiet));
        }
        body.addView(line(es ? "Para ver contenido en vivo, elige un widget en Mantener."
                : "For live content, choose a widget under Hold.", 13, theme.quiet));
    }

    private void stopHost() {
        if (host == null) return;
        try { host.stopListening(); } catch (RuntimeException unavailable) {}
        host = null;
    }

    void close() {
        closed = true;
        if (task != null) task.cancel(false);
        main.removeCallbacksAndMessages(null);
        stopHost();
    }
}
