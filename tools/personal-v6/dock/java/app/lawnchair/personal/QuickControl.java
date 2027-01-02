package app.lawnchair.personal;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.provider.Settings;
import java.util.function.Consumer;

/** Resolve only trusted Android settings pages and compact panels. */
enum QuickControl {
    WIFI("Wi-Fi", "Wi-Fi", Settings.Panel.ACTION_WIFI, Settings.ACTION_WIFI_SETTINGS),
    BLUETOOTH("Bluetooth", "Bluetooth", null, Settings.ACTION_BLUETOOTH_SETTINGS),
    INTERNET("Internet", "Internet", Settings.Panel.ACTION_INTERNET_CONNECTIVITY, Settings.ACTION_WIRELESS_SETTINGS),
    SOUND("Sonido", "Sound", Settings.Panel.ACTION_VOLUME, Settings.ACTION_SOUND_SETTINGS),
    DISPLAY("Pantalla", "Display", null, Settings.ACTION_DISPLAY_SETTINGS),
    BATTERY("Batería", "Battery", null, Settings.ACTION_BATTERY_SAVER_SETTINGS),
    LOCATION("Ubicación", "Location", null, Settings.ACTION_LOCATION_SOURCE_SETTINGS),
    NOTICES("Notificaciones", "Notifications", null, Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS);

    final String es, en;
    private final String panel, page;

    QuickControl(String es, String en, String panel, String page) {
        this.es = es;
        this.en = en;
        this.panel = panel;
        this.page = page;
    }

    boolean available(Context c) { return resolve(c, false, false, null, null); }
    boolean open(Context c) { return resolve(c, true, false, null, null); }
    boolean details(Context c) { return resolve(c, true, true, null, null); }
    boolean compact() { return panel != null && Build.VERSION.SDK_INT >= 29; }

    boolean confirmation(Context c, String action, Consumer<Intent> request) {
        return this == BLUETOOTH && action != null && request != null
                && resolve(c, true, false, action, request);
    }

    @SuppressWarnings("deprecation") // The int overload exists on every supported version.
    private boolean resolve(Context c, boolean launch, boolean pageFirst, String confirmation,
                            Consumer<Intent> request) {
        PackageManager pm = c.getPackageManager();
        if (pm == null) return false;
        // AOSP can export the settings page even without a radio. Opening
        // that page crashes Settings on some API 28 images.
        try {
            if (this == BLUETOOTH && !pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)
                    && !pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)) return false;
            if (this == WIFI && !pm.hasSystemFeature(PackageManager.FEATURE_WIFI)) return false;
        } catch (RuntimeException unavailable) {
            return false;
        }
        for (int step = 0; step < (request == null ? 2 : 1); step++) {
            boolean usePanel = request == null && (step == 0) != pageFirst;
            if (usePanel && !compact()) continue;
            String action = request != null ? confirmation : usePanel ? panel : page;
            try {
                int flags = PackageManager.MATCH_DEFAULT_ONLY | PackageManager.MATCH_SYSTEM_ONLY;
                for (ResolveInfo result : pm.queryIntentActivities(new Intent(action), flags)) {
                    ActivityInfo a = result.activityInfo;
                    if (a == null || !a.enabled || !a.exported || a.name == null || a.packageName == null
                            || a.packageName.equals(c.getPackageName())) continue;
                    ApplicationInfo app = a.applicationInfo;
                    if (app == null || !app.enabled || (app.flags & ApplicationInfo.FLAG_SUSPENDED) != 0
                            || (app.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) == 0)
                        continue;
                    if (a.permission != null && !a.permission.isEmpty()
                            && c.checkSelfPermission(a.permission) != PackageManager.PERMISSION_GRANTED) continue;
                    if (!launch) return true;
                    try {
                        Intent target = new Intent(action).setClassName(a.packageName, a.name);
                        // The confirmation requires an Activity caller, never a new task.
                        if (request != null) request.accept(target);
                        else c.startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                        return true;
                    } catch (RuntimeException disabled) {
                        // The panel may exist but be disabled by this device or profile.
                    }
                }
            } catch (RuntimeException blocked) {
                // A restricted panel can still have a public settings page.
            }
        }
        return false;
    }
}
