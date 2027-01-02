package app.lawnchair.personal;

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetProviderInfo;
import android.content.SharedPreferences;
import android.view.View;
import app.lawnchair.hotseat.DockWidgets;
import app.lawnchair.peek.PeekWidgets;
import com.android.launcher3.Launcher;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import java.util.Map;

/** Editor access to PeekWidgets' existing per-placement binding. */
final class SwipeWidget {
    private static final int PEEK_HOST = 3405;
    private static final DockWidgets WIDGETS = DockWidgets.INSTANCE;

    private SwipeWidget() {}

    static boolean supported(WorkspaceItemInfo item) {
        // Predictions don't have a permanent placement. They can still use
        // component-based actions, but never borrow a pinned icon's widget.
        return item != null && item.id >= 0 && item.itemType == 0
                && (item.container == -100 || item.container == -101)
                && item.user != null && item.getTargetComponent() != null && !item.isDisabled();
    }

    private static String slot(WorkspaceItemInfo item) {
        // Match v6 PeekWidgets.iconKey exactly, including the user handle hash.
        return "peek_v4:icon:" + item.id + ":" + item.user.hashCode() + ":"
                + item.getTargetComponent().flattenToString();
    }

    static boolean enabled(View source) {
        return source != null && source.getTag() instanceof WorkspaceItemInfo
                && supported((WorkspaceItemInfo) source.getTag())
                && PeekWidgets.INSTANCE.hasSwipeWidget(source);
    }

    // A successful replacement allocates a fresh positive ID before releasing
    // the previous one. A cancelled picker leaves this value unchanged.
    static int id(Launcher home, WorkspaceItemInfo item) {
        if (home == null || !supported(item)) return 0;
        return Math.max(0, WIDGETS.prefs(home).getInt(slot(item), 0));
    }

    static String label(Launcher home, WorkspaceItemInfo item) {
        if (id(home, item) == 0) return null;
        AppWidgetProviderInfo info = WIDGETS.info(home, slot(item));
        if (info == null) return null;
        CharSequence label = WIDGETS.labelForProvider(home, info);
        return label == null ? null : label.toString();
    }

    static void clear(Launcher home, WorkspaceItemInfo item) {
        int id = id(home, item);
        if (id == 0) return;
        String key = slot(item);
        SharedPreferences prefs = WIDGETS.prefs(home);
        // A stale or duplicate entry must not release a folder's widget or
        // an unrelated ID reused by a different host after restore.
        AppWidgetHost host = new AppWidgetHost(home.getApplicationContext(), PEEK_HOST);
        boolean owned = false;
        try {
            for (int candidate : host.getAppWidgetIds()) {
                if (candidate == id) { owned = true; break; }
            }
        } catch (RuntimeException unavailable) {
            // Remove only the local reference when ownership can't be verified.
        }
        if (owned) {
            for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
                String other = entry.getKey();
                if (!key.equals(other) && other.startsWith("peek_v4:")
                        && Integer.valueOf(id).equals(entry.getValue())) {
                    owned = false;
                    break;
                }
            }
        }
        if (owned) WIDGETS.replace(home, host, key, 0);
        else prefs.edit().remove(key).apply();
    }
}
