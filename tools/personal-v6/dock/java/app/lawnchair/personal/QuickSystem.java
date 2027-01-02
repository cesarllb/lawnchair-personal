package app.lawnchair.personal;

import android.content.Context;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.LauncherApps.ShortcutQuery;
import android.content.pm.LauncherUserInfo;
import android.content.pm.ShortcutInfo;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/** Published shortcuts are owned by their Android user, publisher and opaque ID.
 * Never replace the set of shortcuts pinned by the rest of the launcher. */
final class QuickSystem {
    private static final int FLAGS = ShortcutQuery.FLAG_MATCH_DYNAMIC
            | ShortcutQuery.FLAG_MATCH_MANIFEST | ShortcutQuery.FLAG_MATCH_PINNED;

    // Only surface apps from usable, non-private profiles.
    static boolean active(Context c, LauncherApps apps, UserHandle user) {
        if (user == null) return false;
        if (Process.myUserHandle().equals(user)) return true;
        UserManager users = c.getSystemService(UserManager.class);
        return users.isUserUnlocked(user) && !users.isQuietModeEnabled(user)
                && (Build.VERSION.SDK_INT < 35 || Api35.visible(apps, user));
    }

    private static final class Api35 {
        static boolean visible(LauncherApps apps, UserHandle user) {
            LauncherUserInfo info = apps.getLauncherUserInfo(user);
            return info != null && !UserManager.USER_TYPE_PROFILE_PRIVATE.equals(info.getUserType());
        }
    }

    private static CharSequence label(ShortcutInfo info) {
        CharSequence name = info.getShortLabel();
        return name == null || name.length() == 0 ? info.getLongLabel() : name;
    }

    private static String title(Context c, UserHandle user, String app, CharSequence label) {
        return c.getPackageManager().getUserBadgedLabel(app + " · " + label, user).toString();
    }

    interface Published {
        void accept(QuickAction action, String publisher, String name,
                    LauncherActivityInfo activity, ShortcutInfo shortcut);
    }

    /** Supply the metadata for lazy icon loading alongside each row. No icon
     * queries or extra calls to getShortcuts are needed to build the list. */
    static boolean list(Context c, Published result) {
        LauncherApps apps = c.getSystemService(LauncherApps.class);
        if (!apps.hasShortcutHostPermission()) return false;
        UserManager users = c.getSystemService(UserManager.class);
        for (UserHandle user : apps.getProfiles()) {
            try {
                if (!active(c, apps, user)) continue;
                long serial = users.getSerialNumberForUser(user);
                if (serial < 0) continue;
                List<ShortcutInfo> items = apps.getShortcuts(new ShortcutQuery().setQueryFlags(FLAGS), user);
                if (items == null || items.isEmpty()) continue;
                HashMap<String, LauncherActivityInfo> publishers = new HashMap<>();
                for (LauncherActivityInfo app : apps.getActivityList(null, user)) {
                    if (user.equals(app.getUser())) publishers.putIfAbsent(app.getComponentName().getPackageName(), app);
                }
                HashMap<String, String> labels = new HashMap<>();
                Set<String> seen = new HashSet<>();
                for (ShortcutInfo info : items) {
                    if (Thread.currentThread().isInterrupted()) return true;
                    if (!user.equals(info.getUserHandle()) || !info.isEnabled()) continue;
                    String pkg = info.getPackage();
                    CharSequence name = label(info);
                    if (name == null || name.length() == 0) continue;
                    QuickAction action = QuickAction.shortcut(serial, pkg, info.getId());
                    if (!seen.add(action.encode())) continue;
                    LauncherActivityInfo activity = publishers.get(pkg);
                    String publisher = labels.computeIfAbsent(pkg, key -> c.getPackageManager()
                            .getUserBadgedLabel(activity != null ? activity.getLabel() : key, user).toString());
                    result.accept(action, publisher, name.toString(), activity, info);
                }
            } catch (RuntimeException locked) {
                // The work profile can stop in the middle of a query.
            }
        }
        return true;
    }

    /** Call on a worker after verifying profile and host permission. */
    static Drawable icon(Context c, LauncherApps apps, ShortcutInfo info, LauncherActivityInfo publisher) {
        try {
            Drawable icon = apps.getShortcutBadgedIconDrawable(info, c.getResources().getDisplayMetrics().densityDpi);
            if (icon != null) return icon;
        } catch (RuntimeException missing) {
            // A publisher may remove its icon before we display it.
        }
        return publisher != null && info.getUserHandle().equals(publisher.getUser())
                && info.getPackage().equals(publisher.getComponentName().getPackageName())
                ? publisher.getBadgedIcon(0) : null;
    }

    /** Resolve on demand. Do not store icons or labels that can contain contact names. */
    static void resolve(Context c, QuickAction action, BiConsumer<CharSequence, Drawable> result) {
        LauncherApps apps = c.getSystemService(LauncherApps.class);
        UserHandle user = c.getSystemService(UserManager.class).getUserForSerialNumber(action.serial);
        if (!active(c, apps, user) || !apps.hasShortcutHostPermission()) return;
        ShortcutQuery query = new ShortcutQuery().setQueryFlags(FLAGS).setPackage(action.packageName)
                .setShortcutIds(Collections.singletonList(action.shortcutId));
        List<ShortcutInfo> items = apps.getShortcuts(query, user);
        if (items == null) return;
        for (ShortcutInfo info : items) {
            if (!info.isEnabled() || !user.equals(info.getUserHandle())
                    || !action.packageName.equals(info.getPackage()) || !action.shortcutId.equals(info.getId())) continue;
            LauncherActivityInfo publisher = null;
            for (LauncherActivityInfo app : apps.getActivityList(action.packageName, user)) {
                if (user.equals(app.getUser()) && action.packageName.equals(app.getComponentName().getPackageName())) {
                    publisher = app;
                    break;
                }
            }
            String appName = publisher == null ? action.packageName : publisher.getLabel().toString();
            CharSequence name = label(info);
            if (name != null) result.accept(title(c, user, appName, name), icon(c, apps, info, publisher));
            return;
        }
    }

    static boolean launch(Context c, QuickAction action) {
        LauncherApps apps = c.getSystemService(LauncherApps.class);
        UserHandle user = c.getSystemService(UserManager.class).getUserForSerialNumber(action.serial);
        if (!active(c, apps, user) || !apps.hasShortcutHostPermission()) return false;
        // Android validates availability and permissions at the moment of launch.
        // Never fall back to opening a different action or a different profile.
        apps.startShortcut(action.packageName, action.shortcutId, null, null, user);
        return true;
    }
}
