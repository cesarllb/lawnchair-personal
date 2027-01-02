package app.lawnchair.personal;

import android.content.ActivityNotFoundException;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.provider.MediaStore;
import android.provider.Settings;
import android.speech.RecognizerIntent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Public, current-profile activities for the five built-in dock actions. */
final class QuickIntents {
    private QuickIntents() {}

    static boolean open(Context c, QuickAction.Kind kind) {
        if (c == null || kind == null) return false;
        switch (kind) {
            case CLOCK:
                // Some clocks omit SHOW_ALARMS or protect their API activity.
                // SET_ALARM is only a package lookup. Never send it to an app.
                return start(c, new Intent(AlarmClock.ACTION_SHOW_ALARMS))
                        || start(c, new Intent(Intent.ACTION_QUICK_CLOCK))
                        || mainActivity(c, AlarmClock.ACTION_SHOW_ALARMS, AlarmClock.ACTION_SET_ALARM,
                                "com.google.android.deskclock", "com.android.deskclock",
                                "com.sec.android.app.clockpackage", "com.huawei.deskclock",
                                "com.coloros.alarmclock", "com.oplus.alarmclock");
            case CAMERA:
                // A capture-for-result intent would lose the photo. Only use
                // its handler to find a camera's normal launcher activity.
                return start(c, new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
                        || mainActivity(c, MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA,
                                MediaStore.ACTION_IMAGE_CAPTURE, "com.android.camera",
                                "com.android.camera2", "com.sec.android.app.camera",
                                "com.google.android.GoogleCamera");
            case VOICE:
                // Let the chosen speech app handle audio and display results.
                return start(c, new Intent(RecognizerIntent.ACTION_WEB_SEARCH)
                                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
                                .putExtra(RecognizerIntent.EXTRA_WEB_SEARCH_ONLY, true))
                        || start(c, new Intent(RecognizerIntent.ACTION_VOICE_SEARCH_HANDS_FREE)
                                .putExtra(RecognizerIntent.EXTRA_SECURE, true))
                        || start(c, new Intent(Intent.ACTION_VOICE_COMMAND)
                                .setPackage("com.google.android.googlequicksearchbox"));
            case CALENDAR:
                if (start(c, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR))) {
                    return true;
                }
                Uri now = ContentUris.withAppendedId(Uri.withAppendedPath(CalendarContract.CONTENT_URI, "time"),
                        System.currentTimeMillis());
                return start(c, new Intent(Intent.ACTION_VIEW, now))
                        || mainActivity(c, null, null, "com.android.calendar", "com.google.android.calendar",
                                "com.samsung.android.calendar");
            case SETTINGS:
                return start(c, new Intent(Settings.ACTION_SETTINGS))
                        || mainActivity(c, Settings.ACTION_SETTINGS, null, "com.android.settings");
            default:
                return false;
        }
    }

    private static boolean start(Context c, Intent intent) {
        // An intent can launch even if package visibility filters a query.
        try {
            c.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            return false;
        }
    }

    @SuppressWarnings("deprecation") // The int overload is available throughout API 26+.
    private static boolean mainActivity(Context c, String action, String alternate, String... defaults) {
        PackageManager pm = c.getPackageManager();
        if (pm == null) return false;
        Set<String> tried = new HashSet<>();
        for (String api : new String[]{action, alternate}) {
            if (api == null) continue;
            List<ResolveInfo> matches;
            try {
                matches = pm.queryIntentActivities(new Intent(api), 0);
            } catch (SecurityException restricted) {
                continue;
            }
            for (ResolveInfo match : matches) {
                ActivityInfo info = match.activityInfo;
                if (info != null && info.enabled && info.exported
                        && launch(c, pm, tried, info.packageName)) return true;
            }
        }
        for (String pkg : defaults) {
            if (launch(c, pm, tried, pkg)) return true;
        }
        return false;
    }

    private static boolean launch(Context c, PackageManager pm, Set<String> tried, String pkg) {
        if (pkg == null || pkg.equals(c.getPackageName()) || !tried.add(pkg)) return false;
        try {
            Intent entry = pm.getLaunchIntentForPackage(pkg);
            return entry != null && start(c, entry);
        } catch (SecurityException restricted) {
            return false;
        }
    }
}
