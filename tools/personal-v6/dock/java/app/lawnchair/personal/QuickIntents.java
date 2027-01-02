package app.lawnchair.personal;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Process;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.provider.MediaStore;
import android.provider.Settings;
import android.speech.RecognizerIntent;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Public, current-profile activities for the five built-in dock actions. */
final class QuickIntents {
    private QuickIntents() {}

    static boolean open(Context c, QuickAction.Kind kind) {
        if (c == null || kind == null) return false;
        switch (kind) {
            case CLOCK:
                return alarms(c);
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

    // These OEM clocks can expose just a launcher, without public alarm APIs.
    private static final List<String> CLOCKS = Arrays.asList(
            "com.android.deskclock", "com.sec.android.app.clockpackage", "com.google.android.deskclock",
            "com.huawei.deskclock", "com.hihonor.deskclock", "com.coloros.alarmclock",
            "com.oplus.alarmclock", "com.oneplus.deskclock", "com.vivo.alarmclock",
            "com.asus.deskclock", "com.htc.android.worldclock", "com.meizu.flyme.alarmclock");

    // An implicit alarm intent can route to the system's date/time preferences.
    // Resolve the user's choice first, and restrict every launch to a clock.
    @SuppressWarnings("deprecation")
    private static boolean alarms(Context c) {
        PackageManager pm = c.getPackageManager();
        if (pm == null) return false;
        Map<String, ActivityInfo> show = new LinkedHashMap<>(), setters = new LinkedHashMap<>();
        Set<String> ranked = new LinkedHashSet<>();
        boolean limited = Build.VERSION.SDK_INT >= 30 && c.checkSelfPermission("android.permission.QUERY_ALL_PACKAGES")
                != PackageManager.PERMISSION_GRANTED;
        // SET_ALARM is only a package lookup. Never send it to an app.
        for (String action : new String[]{AlarmClock.ACTION_SHOW_ALARMS, AlarmClock.ACTION_SET_ALARM}) {
            Intent query = new Intent(action);
            Map<String, ActivityInfo> targets = AlarmClock.ACTION_SHOW_ALARMS.equals(action) ? show : setters;
            try {
                ResolveInfo choice = pm.resolveActivity(query, PackageManager.MATCH_DEFAULT_ONLY);
                if (available(c, choice)) {
                    ActivityInfo info = choice.activityInfo;
                    ranked.add(info.packageName);
                    targets.put(info.packageName, info);
                }
                for (ResolveInfo match : pm.queryIntentActivities(query, 0)) {
                    if (!available(c, match)) continue;
                    ActivityInfo info = match.activityInfo;
                    targets.putIfAbsent(info.packageName, info);
                }
            } catch (SecurityException restricted) {
                limited = true;
            }
        }

        // A next alarm can belong to a reminder or another profile. Its creator
        // is only a tie-breaker among clocks. Never execute its PendingIntent.
        Set<String> candidates = new LinkedHashSet<>(show.keySet());
        candidates.addAll(setters.keySet());
        // Third-party clocks may use a brand instead of "clock" in their
        // package name. Support those that implement both alarm actions.
        candidates.removeIf(pkg -> {
            String name = pkg.toLowerCase(Locale.ROOT);
            return !CLOCKS.contains(pkg) && !(show.containsKey(pkg) && setters.containsKey(pkg))
                    && !name.contains("clock") && !name.contains("alarm");
        });
        ranked.retainAll(candidates);
        if (ranked.isEmpty()) {
            String upcoming = nextClock(c);
            if (upcoming != null && (candidates.contains(upcoming) || CLOCKS.contains(upcoming))) ranked.add(upcoming);
        }
        for (String pkg : candidates) if (CLOCKS.contains(pkg)) ranked.add(pkg);
        ranked.addAll(candidates);
        ranked.addAll(CLOCKS);
        for (String pkg : ranked) {
            ActivityInfo handler = show.get(pkg);
            if (handler != null && (handler.permission == null
                    || c.checkSelfPermission(handler.permission) == PackageManager.PERMISSION_GRANTED)
                    && start(c, new Intent(AlarmClock.ACTION_SHOW_ALARMS).setClassName(pkg, handler.name))) {
                return true;
            }
            // MAIN + LAUNCHER deliberately excludes a package's INFO/settings
            // screen, which getLaunchIntentForPackage can return before MAIN.
            Intent launch = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg);
            try {
                ResolveInfo main = pm.resolveActivity(launch, 0);
                if (main != null) {
                    if (!available(c, main) || !pkg.equals(main.activityInfo.packageName)) continue;
                    launch.setClassName(pkg, main.activityInfo.name);
                } else if (!limited) continue;
            } catch (SecurityException restricted) {
                // Package visibility may hide a valid, public launcher.
            }
            if (start(c, launch)) return true;
        }
        return false;
    }

    private static boolean available(Context c, ResolveInfo match) {
        ActivityInfo info = match == null ? null : match.activityInfo;
        if (info == null || !info.exported || !info.enabled || info.name == null || info.packageName == null
                || info.packageName.equals(c.getPackageName()) || "android".equals(info.packageName)) return false;
        ApplicationInfo app = info.applicationInfo;
        if (app != null && (!app.enabled || (app.flags & ApplicationInfo.FLAG_SUSPENDED) != 0)) return false;
        String component = (info.packageName + "/" + info.name + "/" + info.targetActivity).toLowerCase(Locale.ROOT);
        return !component.contains("settings") && !component.contains("systemui")
                && !component.contains("resolveractivity") && !component.contains("chooseractivity")
                && !component.contains("datetime") && !component.contains("timezone");
    }

    private static String nextClock(Context c) {
        try {
            AlarmManager manager = c.getSystemService(AlarmManager.class);
            AlarmManager.AlarmClockInfo alarm = manager == null ? null : manager.getNextAlarmClock();
            PendingIntent entry = alarm == null ? null : alarm.getShowIntent();
            return entry != null && Process.myUserHandle().equals(entry.getCreatorUserHandle())
                    ? entry.getCreatorPackage() : null;
        } catch (SecurityException | IllegalStateException unavailable) {
            return null;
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
