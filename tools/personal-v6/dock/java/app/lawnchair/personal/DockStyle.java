package app.lawnchair.personal;

import android.content.Context;
import android.content.SharedPreferences;
import app.lawnchair.preferences.PreferenceManager;
import app.lawnchair.ui.preferences.visual.Finish;
import app.lawnchair.ui.preferences.visual.SurfaceEffects;
import java.util.Collections;
import java.util.Map;

/** The dock owns its single entry in SurfaceEffects. The area editor never writes it. */
public final class DockStyle {
    static final String FILE = "home_effects_v5";
    static final String AREA = "dock";
    static final String TINT = "dock_tint";
    static final String STRENGTH = "dock_radius";
    static final String FLOATING = "dock_floating";
    private static final String PAUSED_BLUR = "dock_paused_blur";
    private static final int OFF = 0, SOLID = 1, BLUR = 2;

    private final Context context;
    private final SharedPreferences prefs;

    DockStyle(Context context) {
        this.context = context.getApplicationContext();
        prefs = this.context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        ensureMigrated(this.context);
    }

    static void ensureMigrated(Context context) {
        if (context.getSharedPreferences(FILE, 0).contains(FLOATING)) return;
        SharedPreferences legacy = PreferenceManager.getInstance(context).getSp();
        migrate(context, legacy.getBoolean("pref_hotseatBG", false) ? 1 : 0,
                number(legacy.getAll(), "pref_hotseatBGTransparency", 100));
    }

    // Some pre-v6 Lawnchair backups contain floats for IntPref entries.
    private static int number(Map<String, ?> legacy, String key, int fallback) {
        Object value = legacy.get(key);
        return value instanceof Number ? ((Number) value).intValue() : fallback;
    }

    /** The old effects override won even when Lawnchair's background switch was off. */
    public static synchronized void migrate(Context context, int enabled, int opacity) {
        SharedPreferences prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        if (prefs.contains(FLOATING)) return;
        Map<String, ?> old = PreferenceManager.getInstance(context).getSp().getAll();
        int mode = prefs.getInt(AREA, OFF);
        boolean useLegacy = mode == OFF && (enabled != 0 || old.containsKey("pref_hotseatBGTransparency"));
        int tint = useLegacy ? opacity : prefs.getInt(TINT, 60);
        tint = Math.max(0, Math.min(100, tint));
        if (mode == OFF && enabled != 0) mode = SOLID;
        boolean inset = number(old, "pref_hotseatBGVRinsetBottom", 0) > 0
                || (number(old, "pref_hotseatBGHRinsetLeft", 0) > 0
                && number(old, "pref_hotseatBGHRinsetRight", 0) > 0);
        // Existing values and the migration marker survive together. Invalidate
        // a previously read SurfaceEffects map only when the visible style changes.
        boolean changed = mode != prefs.getInt(AREA, OFF) || tint != prefs.getInt(TINT, 60);
        int strength = prefs.getInt(STRENGTH, 20);
        prefs.edit().putInt(AREA, mode).putInt(TINT, tint)
                .putBoolean(FLOATING, mode == OFF || inset).apply();
        if (changed) publish(context, mode, tint, strength);
    }

    boolean enabled() { return mode() != OFF; }
    boolean floating() { return prefs.getBoolean(FLOATING, false); }
    boolean blur() { return mode() == BLUR || (mode() == OFF && prefs.getBoolean(PAUSED_BLUR, false)); }
    int tint() { return prefs.getInt(TINT, 60); }
    int strength() { return prefs.getInt(STRENGTH, 20); }
    private int mode() { return prefs.getInt(AREA, OFF); }

    void enable(boolean value) {
        if (value == enabled()) return;
        boolean gaussian = blur();
        if (!value) prefs.edit().putBoolean(PAUSED_BLUR, gaussian).apply();
        publish(context, value ? (gaussian ? BLUR : SOLID) : OFF, tint(), strength());
    }

    void floating(boolean value) {
        if (value == floating()) return;
        prefs.edit().putBoolean(FLOATING, value).apply();
        publish(context, mode(), tint(), strength());
    }

    void blur(boolean value) {
        if (!enabled() || value == blur()) return;
        publish(context, value ? BLUR : SOLID, tint(), strength());
    }

    void tint(int value) {
        value = Math.max(0, Math.min(100, value));
        if (value != tint()) publish(context, mode(), value, strength());
    }

    void strength(int value) {
        value = Math.max(1, Math.min(50, value));
        if (value != strength()) publish(context, mode(), tint(), value);
    }

    private static void publish(Context context, int mode, int tint, int strength) {
        SurfaceEffects.INSTANCE.save(context,
                Collections.singletonMap(AREA, new Finish(mode, tint, strength)));
    }
}
