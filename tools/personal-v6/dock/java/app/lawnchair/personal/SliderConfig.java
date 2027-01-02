package app.lawnchair.personal;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Objects;

/** One ordered rail per home. Store targets, never icon bitmaps or profile labels. */
final class SliderConfig {
    static final String KEY = "desktop_slider_v1";
    static final int TOP = 0, RIGHT = 1, BOTTOM = 2, LEFT = 3, LIMIT = 32;
    boolean enabled, avoidDock = true;
    int edge = TOP, length = 100, position = 50;
    final ArrayList<QuickAction> items = new ArrayList<>();
    private String original;

    static SliderConfig load(Context c) {
        String raw = current(QuickShortcuts.prefs(c));
        SliderConfig result = decode(raw);
        if (result == null) result = new SliderConfig();
        result.original = raw;
        return result;
    }

    private static String current(SharedPreferences prefs) {
        try {
            return prefs.getString(KEY, null);
        } catch (ClassCastException corrupt) {
            return null;
        }
    }

    private static SliderConfig decode(String raw) {
        if (raw == null || raw.length() > 65536) return null;
        String[] lines = raw.split("\n", LIMIT + 2);
        if (lines.length > LIMIT + 1 || !lines[0].matches("1:[01]:[0-3]:[0-9]{2,3}:[0-9]{1,3}:[01]")) return null;
        String[] parts = lines[0].split(":");
        SliderConfig config = new SliderConfig();
        config.enabled = parts[1].equals("1");
        config.edge = Integer.parseInt(parts[2]);
        config.length = Integer.parseInt(parts[3]);
        config.position = Integer.parseInt(parts[4]);
        config.avoidDock = parts[5].equals("1");
        if (config.length < 25 || config.length > 100 || config.position > 100
                || (config.enabled && lines.length == 1)) return null;
        HashSet<String> seen = new HashSet<>();
        for (int i = 1; i < lines.length; i++) {
            QuickAction item = QuickAction.decode(0, lines[i]);
            if ((item.kind != QuickAction.Kind.APP && item.kind != QuickAction.Kind.SHORTCUT)
                    || !item.encode().equals(lines[i]) || !seen.add(lines[i])) return null;
            config.items.add(item);
        }
        return config;
    }

    // The editor and preference callbacks run on the main thread. Reject a stale draft after restore.
    boolean save(Context c) {
        SharedPreferences prefs = QuickShortcuts.prefs(c);
        if (items.size() > LIMIT || !Objects.equals(original, current(prefs))) return false;
        StringBuilder raw = new StringBuilder("1:").append(enabled ? 1 : 0).append(':').append(edge)
                .append(':').append(length).append(':').append(position).append(':').append(avoidDock ? 1 : 0);
        for (QuickAction item : items) {
            String encoded = item.encode();
            if (encoded.indexOf('\n') >= 0 || encoded.indexOf('\r') >= 0) return false;
            raw.append('\n').append(encoded);
        }
        String next = raw.toString();
        if (decode(next) == null) return false;
        prefs.edit().putString(KEY, next).apply();
        original = next;
        return true;
    }
}
