package app.lawnchair.personal;

import android.app.ActivityOptions;
import android.appwidget.AppWidgetHost;
import android.content.ComponentName;
import android.content.SharedPreferences;
import android.content.pm.LauncherApps;
import android.graphics.Rect;
import android.os.UserManager;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.Toast;
import app.lawnchair.hotseat.DockWidgets;
import com.android.launcher3.AbstractFloatingView;
import com.android.launcher3.Launcher;
import com.android.launcher3.model.data.WorkspaceItemInfo;

/** Per launch component and profile, shared by duplicates on the home screen and dock. */
public final class AppDoubleTap {
    static final int OFF = 0, FLOATING = -1, FAVORITES = -2;
    private static final DockWidgets WIDGETS = DockWidgets.INSTANCE;

    private AppDoubleTap() {}

    public static String key(View cell) {
        if (cell == null || !(cell.getTag() instanceof WorkspaceItemInfo)) return null;
        WorkspaceItemInfo item = (WorkspaceItemInfo) cell.getTag();
        if (item.itemType != 0 || (item.container != -100 && item.container != -101 && item.container != -103)
                || item.user == null || item.isDisabled()) return null;
        ComponentName component = item.getTargetComponent();
        if (component == null) return null;
        try {
            if (Launcher.getLauncher(cell.getContext()) == null) return null;
            UserManager users = cell.getContext().getSystemService(UserManager.class);
            long serial = users == null ? -1 : users.getSerialNumberForUser(item.user);
            return serial < 0 ? null : QuickWidgetGroup.TAP_PREFIX + serial + ":" + component.flattenToString();
        } catch (RuntimeException unavailable) {
            return null;
        }
    }

    static int action(View cell, String key) {
        SharedPreferences prefs = WIDGETS.prefs(cell.getContext());
        int mode = prefs.getInt(key + ":mode", OFF);
        if (mode == FLOATING) return FLOATING;
        if (mode == FAVORITES && !key.endsWith(":hold")) return FAVORITES;
        return Math.max(OFF, prefs.getInt(key, 0));
    }

    public static boolean enabled(View cell, String key) {
        return key != null && action(cell, key) != OFF;
    }

    static void select(Launcher home, String key, int mode) {
        SharedPreferences prefs = WIDGETS.prefs(home);
        if (prefs.getInt(key, 0) > 0) {
            WIDGETS.replace(home, new AppWidgetHost(home, QuickWidgetGroup.TAP_HOST), key, 0);
        }
        if (mode == FLOATING || (mode == FAVORITES && !key.endsWith(":hold")))
            prefs.edit().putInt(key + ":mode", mode).apply();
        else prefs.edit().remove(key + ":mode").apply();
    }

    public static void edit(View source) {
        String key = key(source);
        if (key == null || !QuickShortcuts.editable(source, true)) return;
        Launcher home = Launcher.getLauncher(source.getContext());
        if (home == null || home.isFinishing() || home.isDestroyed()) return;
        AbstractFloatingView.closeAllOpenViews(home, false);
        new DoubleTapPanel(home, source, key).edit();
    }

    /** False delegates once to the launcher's original click handler. */
    public static boolean run(View cell, String key) {
        if (key == null || !key.equals(key(cell))) return false;
        Launcher home = Launcher.getLauncher(cell.getContext());
        if (home == null || home.isFinishing() || home.isDestroyed() || home.isWorkspaceLocked()) return false;
        int action = action(cell, key);
        if (action == OFF) return false;
        if (action == FAVORITES) return PhoneFavorites.open(cell);
        try {
            if (action == FLOATING) return launch(home, cell);
            if (new DoubleTapPanel(home, cell, key).widget(action)) return true;
        } catch (RuntimeException unavailable) {
            if (action == FLOATING) return false;
        }
        Toast.makeText(home, NestedFolders.es(home)
                ? "Widget no disponible. Desbloquea su perfil o elige otro en Doble toque."
                : "Widget unavailable. Unlock its profile or choose another in Double tap.",
                Toast.LENGTH_LONG).show();
        return false;
    }

    // Preferred bounds are a public Android request. The system controls freeform support.
    private static boolean launch(Launcher home, View cell) {
        WorkspaceItemInfo item = (WorkspaceItemInfo) cell.getTag();
        LauncherApps apps = home.getSystemService(LauncherApps.class);
        ComponentName component = item.getTargetComponent();
        if (apps == null || component == null || !apps.isActivityEnabled(component, item.user)) return false;
        DisplayMetrics screen = home.getResources().getDisplayMetrics();
        Rect area = new Rect();
        cell.getWindowVisibleDisplayFrame(area);
        if (area.isEmpty()) area.set(0, 0, screen.widthPixels, screen.heightPixels);
        int w = Math.min(Math.round(area.width() * .84f), Math.round(540 * screen.density));
        int h = Math.min(Math.round(area.height() * .70f), Math.round(720 * screen.density));
        int left = area.centerX() - w / 2, top = area.centerY() - h / 2;
        ActivityOptions options = ActivityOptions.makeBasic().setLaunchBounds(new Rect(left, top, left + w, top + h));
        apps.startMainActivity(component, item.user, null, options.toBundle());
        return true;
    }
}
