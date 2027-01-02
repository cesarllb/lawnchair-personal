package app.lawnchair.personal;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Process;
import android.telecom.TelecomManager;
import android.view.View;
import app.lawnchair.hotseat.DockWidgets;
import com.android.launcher3.AbstractFloatingView;
import com.android.launcher3.Launcher;
import com.android.launcher3.model.data.WorkspaceItemInfo;

/** Contacts stay in the current user's address book. Never map another profile's phone icon here. */
public final class PhoneFavorites {
    private PhoneFavorites() {}

    static boolean isDialer(Launcher home, WorkspaceItemInfo item) {
        if (item == null || item.itemType != 0 || item.isDisabled()
                || !Process.myUserHandle().equals(item.user) || item.getTargetComponent() == null) return false;
        try {
            TelecomManager phone = home.getSystemService(TelecomManager.class);
            String role = phone == null ? null : phone.getDefaultDialerPackage();
            if (role == null || role.isEmpty()) {
                ResolveInfo dial = home.getPackageManager().resolveActivity(
                        new Intent(Intent.ACTION_DIAL, Uri.parse("tel:")),
                        android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
                if (dial == null || dial.activityInfo == null) return false;
                role = dial.activityInfo.packageName;
                if ("android".equals(role)) return false;
            }
            return item.getTargetComponent().getPackageName().equals(role);
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    private static String slot(WorkspaceItemInfo item) {
        return "favorite_swipe:" + (item.container == -103 ? -103 : item.id) + ":"
                + item.user.hashCode() + ":" + item.getTargetComponent().flattenToString();
    }

    static void setSwipe(Launcher home, WorkspaceItemInfo item, boolean enabled) {
        SharedPreferences.Editor edit = DockWidgets.INSTANCE.prefs(home).edit();
        if (enabled) edit.putBoolean(slot(item), true);
        else edit.remove(slot(item));
        edit.apply();
    }

    // The native gesture listener checks this repeatedly while scrolling. Look up
    // the Telecom role only when opening the contacts sheet, never on MOVE.
    public static boolean swipeEnabled(View source) {
        if (source == null || !(source.getTag() instanceof WorkspaceItemInfo)) return false;
        WorkspaceItemInfo item = (WorkspaceItemInfo)source.getTag();
        if (item.itemType != 0 || !Process.myUserHandle().equals(item.user)
                || item.getTargetComponent() == null || item.isDisabled()
                || (item.container != -103 && !SwipeWidget.supported(item))) return false;
        return DockWidgets.INSTANCE.prefs(source.getContext()).getBoolean(slot(item), false);
    }

    public static boolean showSwipe(View source) {
        return swipeEnabled(source) && open(source);
    }

    static boolean open(View source) {
        if (AppDoubleTap.key(source) == null || !source.isAttachedToWindow()) return false;
        Launcher home = Launcher.getLauncher(source.getContext());
        if (home == null || home.isFinishing() || home.isDestroyed() || home.isWorkspaceLocked()
                || !isDialer(home, (WorkspaceItemInfo)source.getTag())) return false;
        AbstractFloatingView.closeAllOpenViews(home, false);
        new FavoritesDialog(home).open();
        return true;
    }
}
