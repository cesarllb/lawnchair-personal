package app.lawnchair.personal;

import android.content.ComponentName;
import android.content.pm.LauncherApps;
import android.content.pm.LauncherApps.ShortcutQuery;
import android.content.pm.ShortcutInfo;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.UserHandle;
import com.android.launcher3.Launcher;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Shortcuts for a single app icon, kept only for the lifetime of its menu. */
final class HoldActions {
    private static final int LIMIT = 3;

    private HoldActions() {}

    static final class Entry {
        final String label;
        final Drawable icon;
        private final ComponentName activity;
        private final UserHandle user;
        private final String id;

        private Entry(ShortcutInfo info, Drawable icon) {
            label = label(info);
            this.icon = icon;
            activity = info.getActivity();
            user = info.getUserHandle();
            id = info.getId();
        }
    }

    private static String label(ShortcutInfo info) {
        CharSequence text = info.getShortLabel();
        if (text == null || text.toString().trim().isEmpty()) text = info.getLongLabel();
        return text == null ? "" : text.toString().trim();
    }

    private static List<ShortcutInfo> query(Launcher home, LauncherApps apps,
            ComponentName target, UserHandle user, String id) {
        if (target == null || user == null || apps == null || !apps.hasShortcutHostPermission()
                || !QuickSystem.active(home, apps, user) || !apps.isActivityEnabled(target, user))
            return Collections.emptyList();
        ShortcutQuery query = new ShortcutQuery().setPackage(target.getPackageName())
                .setActivity(target)
                .setQueryFlags(ShortcutQuery.FLAG_MATCH_DYNAMIC | ShortcutQuery.FLAG_MATCH_MANIFEST);
        if (id != null) query.setShortcutIds(Collections.singletonList(id));
        List<ShortcutInfo> found = apps.getShortcuts(query, user);
        if (found == null) return Collections.emptyList();
        List<ShortcutInfo> valid = new ArrayList<>();
        for (ShortcutInfo info : found) {
            if (info == null || !info.isEnabled() || (!info.isDeclaredInManifest() && !info.isDynamic())
                    || !user.equals(info.getUserHandle()) || !target.equals(info.getActivity())
                    || !target.getPackageName().equals(info.getPackage())
                    || info.getId() == null || info.getId().isEmpty()
                    || (id != null && !id.equals(info.getId())) || label(info).isEmpty()) continue;
            valid.add(info);
        }
        return valid;
    }

    private static boolean available(Launcher home, WorkspaceItemInfo item) {
        return home != null && !home.isFinishing() && !home.isDestroyed()
                && item != null && item.itemType == 0 && !item.isDisabled();
    }

    static List<Entry> load(Launcher home, WorkspaceItemInfo item) {
        try {
            if (!available(home, item)) return Collections.emptyList();
            LauncherApps apps = home.getSystemService(LauncherApps.class);
            List<ShortcutInfo> actions = query(home, apps, item.getTargetComponent(), item.user, null);
            if (actions.isEmpty()) return Collections.emptyList();
            // Launcher3 PopupPopulator orders each group by rank and reserves up to
            // two places for dynamic shortcuts when the menu overflows.
            actions.sort((a, b) -> a.isDeclaredInManifest() == b.isDeclaredInManifest()
                    ? Integer.compare(a.getRank(), b.getRank()) : a.isDeclaredInManifest() ? -1 : 1);
            Set<String> seen = new HashSet<>();
            List<ShortcutInfo> visible = new ArrayList<>(LIMIT);
            int dynamic = 0;
            for (ShortcutInfo info : actions) {
                if (!seen.add(info.getId())) continue;
                if (visible.size() == LIMIT) {
                    if (dynamic >= 2) break;
                    if (!info.isDynamic()) continue;
                    visible.remove(LIMIT - 1 - dynamic);
                }
                visible.add(info);
                if (info.isDynamic()) dynamic++;
            }
            List<Entry> entries = new ArrayList<>(visible.size());
            for (ShortcutInfo info : visible)
                entries.add(new Entry(info, QuickSystem.icon(home, apps, info, null)));
            return entries;
        } catch (RuntimeException unavailable) {
            return Collections.emptyList();
        }
    }

    static boolean launch(Launcher home, WorkspaceItemInfo item, Entry entry, Rect bounds) {
        try {
            if (!available(home, item) || entry == null || !entry.user.equals(item.user)
                    || !entry.activity.equals(item.getTargetComponent())) return false;
            LauncherApps apps = home.getSystemService(LauncherApps.class);
            // Shortcuts may be revoked or reassigned while the menu is visible.
            if (query(home, apps, entry.activity, entry.user, entry.id).isEmpty()) return false;
            apps.startShortcut(entry.activity.getPackageName(), entry.id, bounds, null, entry.user);
            return true;
        } catch (RuntimeException unavailable) {
            return false;
        }
    }
}
