package app.lawnchair.personal;

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetProviderInfo;
import android.content.SharedPreferences;
import android.os.Build;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Stable slots keep Android widget IDs independent of the visual ordering. */
public final class QuickWidgetGroup {
    static final int LIMIT = 6;
    private static final String PREFIX = "compact_widget:";
    private static final int FIRST_HOST = 0x517400;
    static final String TAP_PREFIX = "double_widget:";
    static final int TAP_HOST = 0x517500;
    private final int slot;
    private final SharedPreferences prefs;

    QuickWidgetGroup(SharedPreferences prefs, int slot) {
        this.prefs = prefs;
        this.slot = slot;
    }

    String key(int index) { return PREFIX + slot + ":" + index; }
    private String orderKey() { return PREFIX + slot + ":order"; }
    int hostId() { return FIRST_HOST + slot; }
    int id(int index) { return prefs.getInt(key(index), 0); }
    int size(int index) { return Math.max(0, Math.min(4, prefs.getInt(key(index) + ":size", 0))); }

    String frame(int index) {
        try {
            return prefs.getString("widget_frame:" + key(index), "");
        } catch (ClassCastException invalid) {
            return "";
        }
    }

    // Commit a whole move, including any displaced neighbours, or none of it.
    boolean place(List<Integer> items, int[] ids, String[] frames) {
        if (items.size() != ids.length || frames.length != ids.length || !items.equals(items())) return false;
        SharedPreferences.Editor write = prefs.edit();
        for (int i = 0; i < ids.length; ++i) {
            int n = items.get(i);
            if (ids[i] <= 0 || id(n) != ids[i]) return false;
            String name = "widget_frame:" + key(n);
            if (frames[i] == null) write.remove(name);
            else write.putString(name, frames[i]);
        }
        write.apply();
        return true;
    }

    public static int hostId(String key) {
        if (key != null && key.startsWith(TAP_PREFIX) && !key.endsWith(":mode")) return TAP_HOST;
        int prefix = PREFIX.length();
        if (key == null || key.length() != prefix + 3 || !key.startsWith(PREFIX)
                || key.charAt(prefix + 1) != ':') return 0;
        int slot = key.charAt(prefix) - '0', item = key.charAt(prefix + 2) - '0';
        return slot >= 0 && slot < QuickAction.SLOTS && item >= 0 && item < LIMIT ? FIRST_HOST + slot : 0;
    }

    // The order string contains one digit per occupied slot, never a widget ID.
    List<Integer> items() {
        List<Integer> result = new ArrayList<>(LIMIT);
        String order = prefs.getString(orderKey(), "");
        for (int i = 0; i < order.length(); i++) {
            int n = order.charAt(i) - '0';
            if (n >= 0 && n < LIMIT && !result.contains(n) && id(n) > 0) result.add(n);
        }
        for (int i = 0; i < LIMIT; i++) if (id(i) > 0 && !result.contains(i)) result.add(i);
        return result;
    }

    int empty() {
        for (int i = 0; i < LIMIT; ++i) if (id(i) <= 0) return i;
        return -1;
    }

    private void order(SharedPreferences.Editor edit, List<Integer> items) {
        if (items.isEmpty()) {
            edit.remove(orderKey());
            return;
        }
        StringBuilder text = new StringBuilder();
        for (int n : items) text.append(n);
        edit.putString(orderKey(), text.toString());
    }

    void move(int index, int direction) {
        List<Integer> items = items();
        int from = items.indexOf(index), to = from + direction;
        if (from < 0 || to < 0 || to >= items.size()) return;
        Collections.swap(items, from, to);
        SharedPreferences.Editor edit = prefs.edit();
        order(edit, items);
        edit.apply();
    }

    void resize(int index, int choice) {
        if (id(index) <= 0 || choice < 0 || choice > 4) return;
        prefs.edit().putInt(key(index) + ":size", choice).apply();
    }

    public static void prepare(SharedPreferences prefs, SharedPreferences.Editor edit, String key, int id) {
        int host = hostId(key);
        if ((host != 0 || (key != null && key.startsWith("peek_v4:"))) && prefs.getInt(key, 0) != id)
            edit.remove("widget_frame:" + key);
        if (host == TAP_HOST) {
            // A successful picker result replaces floating mode in the same commit.
            if (id > 0) edit.remove(key + ":mode");
            return;
        }
        if (host == 0 || prefs.getInt(key, 0) == id) return;
        QuickWidgetGroup group = new QuickWidgetGroup(prefs, host - FIRST_HOST);
        int n = key.charAt(key.length() - 1) - '0';
        List<Integer> items = group.items();
        if (id <= 0) items.remove(Integer.valueOf(n));
        else if (!items.contains(n)) items.add(n);
        group.order(edit, items);
        edit.remove(key + ":size");
    }

    public static boolean canRelease(SharedPreferences prefs, AppWidgetHost host, String key, int old) {
        int target = hostId(key);
        if (target == 0) return true;
        // Refuse to delete stale IDs from another host or another live entry.
        if (target == TAP_HOST) {
            for (java.util.Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
                if (entry.getKey().startsWith(TAP_PREFIX) && !entry.getKey().endsWith(":mode")
                        && Integer.valueOf(old).equals(entry.getValue())) return false;
            }
        } else {
            QuickWidgetGroup group = new QuickWidgetGroup(prefs, target - FIRST_HOST);
            for (int i = 0; i < LIMIT; i++) if (group.id(i) == old) return false;
        }
        try {
            for (int id : host.getAppWidgetIds()) if (id == old) return true;
        } catch (RuntimeException unavailable) {
            // The service can be unavailable while a profile is locked.
        }
        return false;
    }

    static int heightDp(AppWidgetProviderInfo provider, float density, int choice) {
        int minimum = Math.round(provider.minHeight / density);
        boolean vertical = (provider.resizeMode & AppWidgetProviderInfo.RESIZE_VERTICAL) != 0;
        int floor = vertical && provider.minResizeHeight > 0
                ? Math.min(minimum, Math.round(provider.minResizeHeight / density)) : minimum;
        int cells = Build.VERSION.SDK_INT >= 31 ? Math.min(8, provider.targetCellHeight) : 0;
        int automatic = Math.max(minimum, Math.max(cells * 76, vertical ? 248 : 104));
        int wanted = choice == 1 ? 128 : choice == 2 ? 248 : choice == 3 ? 396 : choice == 4 ? 560 : automatic;
        if (Build.VERSION.SDK_INT >= 31 && vertical && provider.maxResizeHeight > 0) {
            wanted = Math.min(wanted, Math.round(provider.maxResizeHeight / density));
        }
        // Allow tall mail and calendar collections to scroll with the sheet.
        // AppWidgetHostView deducts Android's default padding when reporting sizes.
        return Math.max(96, Math.min(800, Math.max(floor, wanted))) + 16;
    }
}
