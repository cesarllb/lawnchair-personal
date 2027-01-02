"""Run the real quick action dispatcher against simulated Android activity handlers."""
from pathlib import Path
import subprocess
import tempfile

SOURCE = Path(__file__).resolve().parents[2] / "dock/java/app/lawnchair/personal"


def stub(folder, name, src):
    package, cls = name.rsplit(".", 1)
    file = folder / (cls + ".java")
    file.write_text(f"package {package};\n{src}\n", encoding="utf-8")


def android(folder):
    stub(folder, "android.content.ActivityNotFoundException",
         "public class ActivityNotFoundException extends RuntimeException {}")
    stub(folder, "android.net.Uri", """
public class Uri {
    public final String path;
    public Uri(String path) { this.path = path; }
    public static Uri withAppendedPath(Uri uri, String name) { return new Uri(uri.path + "/" + name); }
}""")
    stub(folder, "android.content.ContentUris", """
import android.net.Uri;
public class ContentUris {
    public static Uri withAppendedId(Uri u, long id) { return Uri.withAppendedPath(u, Long.toString(id)); }
}""")
    stub(folder, "android.content.Intent", """
import android.net.Uri;
import java.util.*;
public class Intent {
    public static final int FLAG_ACTIVITY_NEW_TASK = 0x10000000;
    public static final String ACTION_MAIN = "android.intent.action.MAIN",
        ACTION_VIEW = "android.intent.action.VIEW", ACTION_QUICK_CLOCK = "android.intent.action.QUICK_CLOCK",
        ACTION_VOICE_COMMAND = "android.intent.action.VOICE_COMMAND",
        CATEGORY_APP_CALENDAR = "android.intent.category.APP_CALENDAR",
        CATEGORY_LAUNCHER = "android.intent.category.LAUNCHER";

    public final String action;
    public final Map<String,Object> extras = new HashMap<>();
    public String pkg, category, component;
    public Uri data;
    public int flags;
    public Intent(String a) { action = a; }
    public Intent(String a, Uri d) { this(a); data = d; }
    public static Intent makeMainSelectorActivity(String a, String cat) {
        Intent i = new Intent(a);
        i.category = cat;
        return i;
    }
    public Intent putExtra(String k, Object value) { extras.put(k, value); return this; }
    public Intent setClassName(String p, String cls) {
        assert pkg == null || pkg.equals(p);
        pkg = p;
        component = cls;
        return this;
    }
    public Intent addCategory(String cat) { category = cat; return this; }
    public Intent setPackage(String p) { pkg = p; return this; }
    public Intent addFlags(int bits) { flags |= bits; return this; }
}""")
    stub(folder, "android.provider.AlarmClock", """
public class AlarmClock {
    public static final String ACTION_SHOW_ALARMS = "android.intent.action.SHOW_ALARMS",
        ACTION_SET_ALARM = "android.intent.action.SET_ALARM";
}""")
    stub(folder, "android.provider.CalendarContract", """
public class CalendarContract {
    public static final android.net.Uri CONTENT_URI = new android.net.Uri("content://com.android.calendar");
}""")
    stub(folder, "android.provider.MediaStore", """
public class MediaStore {
    public static final String INTENT_ACTION_STILL_IMAGE_CAMERA = "android.media.action.STILL_IMAGE_CAMERA",
        ACTION_IMAGE_CAPTURE = "android.media.action.IMAGE_CAPTURE";
}""")
    stub(folder, "android.provider.Settings", """
public class Settings {
    public static final String ACTION_SETTINGS = "android.settings.SETTINGS",
      ACTION_WIFI_SETTINGS = "android.settings.WIFI_SETTINGS",
      ACTION_BLUETOOTH_SETTINGS = "android.settings.BLUETOOTH_SETTINGS",
      ACTION_WIRELESS_SETTINGS = "android.settings.WIRELESS_SETTINGS",
      ACTION_SOUND_SETTINGS = "android.settings.SOUND_SETTINGS",
      ACTION_DISPLAY_SETTINGS = "android.settings.DISPLAY_SETTINGS",
      ACTION_BATTERY_SAVER_SETTINGS = "android.settings.BATTERY_SAVER_SETTINGS",
      ACTION_LOCATION_SOURCE_SETTINGS = "android.settings.LOCATION_SOURCE_SETTINGS",
      ACTION_ALL_APPS_NOTIFICATION_SETTINGS = "android.settings.ALL_APPS_NOTIFICATION_SETTINGS";
    public static class Panel {
        public static final String ACTION_WIFI = "android.settings.panel.action.WIFI",
          ACTION_INTERNET_CONNECTIVITY = "android.settings.panel.action.INTERNET_CONNECTIVITY",
          ACTION_VOLUME = "android.settings.panel.action.VOLUME";
    }
}""")
    stub(folder, "android.speech.RecognizerIntent", """
public class RecognizerIntent {
    public static final String ACTION_WEB_SEARCH = "android.speech.action.WEB_SEARCH",
        ACTION_VOICE_SEARCH_HANDS_FREE = "android.speech.action.VOICE_SEARCH_HANDS_FREE",
        EXTRA_LANGUAGE_MODEL = "android.speech.extra.LANGUAGE_MODEL", LANGUAGE_MODEL_WEB_SEARCH = "web_search",
        EXTRA_WEB_SEARCH_ONLY = "android.speech.extra.WEB_SEARCH_ONLY",
        EXTRA_SECURE = "android.speech.extras.EXTRA_SECURE";
}""")
    stub(folder, "android.os.Build", "public class Build { public static class VERSION { public static int SDK_INT=35; } }")
    stub(folder, "android.os.UserHandle", "public class UserHandle {}")
    stub(folder, "android.os.Process", """
public class Process {
    private static final UserHandle CURRENT = new UserHandle();
    public static UserHandle myUserHandle() { return CURRENT; }
}""")
    stub(folder, "android.app.PendingIntent", """
public class PendingIntent {
    public String pkg;
    public android.os.UserHandle owner = android.os.Process.myUserHandle();
    public String getCreatorPackage() { return pkg; }
    public android.os.UserHandle getCreatorUserHandle() { return owner; }
    public void send() { throw new AssertionError("unsafe arbitrary callback"); }
}""")
    stub(folder, "android.app.AlarmManager", """
public class AlarmManager {
    public boolean denied;
    public int reads;
    public final AlarmClockInfo next = new AlarmClockInfo();
    public AlarmClockInfo getNextAlarmClock() {
        reads++;
        if (denied) throw new SecurityException();
        return next;
    }
    public static class AlarmClockInfo {
        public PendingIntent entry;
        public PendingIntent getShowIntent() { return entry; }
    }
}""")
    stub(folder, "android.content.pm.ApplicationInfo", """
public class ApplicationInfo {
    public static final int FLAG_SUSPENDED = 1 << 30, FLAG_SYSTEM = 1, FLAG_UPDATED_SYSTEM_APP = 128;
    public boolean enabled = true;
    public int flags;
}""")
    stub(folder, "android.content.pm.ActivityInfo", """
public class ActivityInfo {
    public String packageName, name, permission, targetActivity;
    public ApplicationInfo applicationInfo = new ApplicationInfo();
    public boolean enabled = true, exported = true;
}""")
    stub(folder, "android.content.pm.ResolveInfo", """
public class ResolveInfo {
    public final ActivityInfo activityInfo = new ActivityInfo();
    public ResolveInfo(String pkg) { this(pkg, pkg + ".AlarmList"); }
    public ResolveInfo(String pkg, String cls) { activityInfo.packageName = pkg; activityInfo.name = cls; }
}""")
    stub(folder, "android.content.pm.PackageManager", """
import android.content.Intent;
import java.util.*;
public class PackageManager {
    public static final String FEATURE_BLUETOOTH = "android.hardware.bluetooth",
            FEATURE_BLUETOOTH_LE = "android.hardware.bluetooth_le", FEATURE_WIFI = "android.hardware.wifi";
    public final Set<String> features = new HashSet<>(List.of(FEATURE_WIFI, FEATURE_BLUETOOTH));
    public boolean hasSystemFeature(String capability) { return features.contains(capability); }
    public static int MATCH_DEFAULT_ONLY = 0x10000, MATCH_SYSTEM_ONLY = 0x100000, PERMISSION_GRANTED = 0;
    public boolean restricted;
    public final Map<String,ResolveInfo> defaults = new HashMap<>();
    public final Map<String,ResolveInfo> main = new HashMap<>();
    public ResolveInfo resolveActivity(Intent intent, int flags) {
        if (restricted) throw new SecurityException();
        if (Intent.ACTION_MAIN.equals(intent.action)) {
            assert Intent.CATEGORY_LAUNCHER.equals(intent.category);
            assert intent.pkg != null;
            lookedUp.add(intent.pkg);
            if (main.containsKey(intent.pkg)) return main.get(intent.pkg);
            return installed.contains(intent.pkg) ? new ResolveInfo(intent.pkg, intent.pkg + ".Home") : null;
        }
        assert flags == MATCH_DEFAULT_ONLY;
        return defaults.get(intent.action);
    }
    public final Map<String,List<ResolveInfo>> handlers = new HashMap<>();
    public final Set<String> installed = new HashSet<>();
    public final List<String> lookedUp = new ArrayList<>();
    public List<ResolveInfo> queryIntentActivities(Intent i, int flags) {
        if (restricted) throw new SecurityException();
        return handlers.getOrDefault(i.action, Collections.emptyList());
    }
    public Intent getLaunchIntentForPackage(String name) {
        lookedUp.add(name);
        if ("blocked".equals(name)) throw new SecurityException();
        return installed.contains(name) ? new Intent(Intent.ACTION_MAIN).setPackage(name) : null;
    }
}""")
    stub(folder, "android.content.Context", """
import android.content.pm.PackageManager;
import android.provider.*;
import java.util.*;
public class Context {
    public final PackageManager pm = new PackageManager();
    public final List<Intent> attempts = new ArrayList<>();
    public String accept, deny;
    public boolean limited;
    public final android.app.AlarmManager manager = new android.app.AlarmManager();
    public <T> T getSystemService(Class<T> type) { return type.cast(manager); }
    public int checkSelfPermission(String permission) {
        return permission.equals("android.permission.QUERY_ALL_PACKAGES") && !limited ? 0 : -1;
    }
    public PackageManager getPackageManager() { return pm; }
    public String getPackageName() { return "launcher"; }
    public void startActivity(Intent i) {
        assert i.flags == Intent.FLAG_ACTIVITY_NEW_TASK;
        // Never create alarms, or invoke a camera flow that needs a result receiver.
        assert !AlarmClock.ACTION_SET_ALARM.equals(i.action);
        assert !Intent.ACTION_QUICK_CLOCK.equals(i.action);
        assert !"android.settings.DATE_SETTINGS".equals(i.action);
        if (AlarmClock.ACTION_SHOW_ALARMS.equals(i.action)) {
            assert i.pkg != null && i.component != null : "never use an implicit alarm intent";
            assert !i.pkg.contains("settings") && !i.component.contains("Settings");
        }
        assert !MediaStore.ACTION_IMAGE_CAPTURE.equals(i.action);
        attempts.add(i);
        String target = i.pkg != null ? i.pkg : i.action;
        if (target.equals(deny) || i.action.equals(deny)) throw new SecurityException();
        if (!target.equals(accept)) throw new ActivityNotFoundException();
    }
}""")


def tests(folder):
    stub(folder, "app.lawnchair.personal.QuickIntentsTest", """
import android.content.*;
import android.content.pm.ResolveInfo;
import android.provider.*;
import android.speech.RecognizerIntent;
import java.util.*;
import app.lawnchair.personal.QuickAction.Kind;
import static app.lawnchair.personal.QuickAction.Kind.*;

public class QuickIntentsTest {
    static void controls() {
        String[] pages = {Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_BLUETOOTH_SETTINGS,
                Settings.ACTION_WIRELESS_SETTINGS, Settings.ACTION_SOUND_SETTINGS,
                Settings.ACTION_DISPLAY_SETTINGS, Settings.ACTION_BATTERY_SAVER_SETTINGS,
                Settings.ACTION_LOCATION_SOURCE_SETTINGS, Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS};
        for (QuickControl control : QuickControl.values()) {
            Context c = new Context();
            String page = pages[control.ordinal()];
            assert !control.available(c) && !control.open(c);
            ResolveInfo fake = new ResolveInfo("com.otherapp");
            ResolveInfo settings = new ResolveInfo("com.android.settings", "PublicPage");
            c.pm.handlers.put(page, Arrays.asList(fake, settings));
            assert !control.available(c);
            settings.activityInfo.applicationInfo.flags = 1;
            settings.activityInfo.permission = "vendor.private";
            assert !control.available(c);
            settings.activityInfo.permission = null;
            settings.activityInfo.exported = false;
            assert !control.available(c);
            settings.activityInfo.exported = true;
            c.accept = settings.activityInfo.packageName;
            if (control == QuickControl.BLUETOOTH || control == QuickControl.WIFI) {
                c.pm.features.clear();
                assert !control.available(c) && !control.open(c) && c.attempts.isEmpty();
                c.pm.features.add(control == QuickControl.WIFI ? "android.hardware.wifi"
                        : "android.hardware.bluetooth_le");
            }
            assert control.available(c) && c.attempts.isEmpty();
            assert control.open(c) && c.attempts.size() == 1;
            Intent launched = c.attempts.get(0);
            assert launched.action.equals(page) && launched.component.equals("PublicPage");
            settings.activityInfo.enabled = false;
            assert !control.open(c);
            settings.activityInfo.enabled = true;
            c.pm.restricted = true;
            assert !control.open(c) && c.attempts.size() == 1;
        }
        for (int api : new int[]{26, 28, 29, 35}) {
            android.os.Build.VERSION.SDK_INT = api;
            Context c = new Context();
            ResolveInfo settings = new ResolveInfo("android.settings", "Wifi");
            settings.activityInfo.applicationInfo.flags = 128;
            c.accept = settings.activityInfo.packageName;
            c.pm.handlers.put(Settings.Panel.ACTION_WIFI, List.of(settings));
            assert QuickControl.WIFI.available(c) == (api >= 29);
            c.pm.handlers.put(Settings.ACTION_WIFI_SETTINGS, List.of(settings));
            c.deny = Settings.Panel.ACTION_WIFI;
            assert QuickControl.WIFI.open(c) && c.attempts.size() == (api >= 29 ? 2 : 1);
            assert c.attempts.get(c.attempts.size()-1).action.equals(Settings.ACTION_WIFI_SETTINGS);
        }
    }
    static Intent run(Context c, Kind kind, String available, int expectedAttempts) {
        c.accept = available;
        if (!QuickIntents.open(c, kind)) throw new AssertionError(kind);
        assert c.attempts.size() == expectedAttempts : kind;
        return c.attempts.get(expectedAttempts - 1);
    }
    static void mainActivity(Kind kind, String pkg, String denied, int count) {
        Context c = new Context();
        c.pm.restricted = true;
        c.deny = denied;
        c.pm.installed.add(pkg);
        assert run(c, kind, pkg, count).action.equals(Intent.ACTION_MAIN);
    }

    static void clocks() {
        String show = AlarmClock.ACTION_SHOW_ALARMS, set = AlarmClock.ACTION_SET_ALARM;
        String google = "com.google.android.deskclock", samsung = "com.sec.android.app.clockpackage";
        ResolveInfo system = new ResolveInfo("com.android.settings", "DateTimeSettings");
        ResolveInfo fake = new ResolveInfo("com.vendor.assistant");
        ResolveInfo disabled = new ResolveInfo("disabled.clock"), hidden = new ResolveInfo("private.clock");
        disabled.activityInfo.enabled = false;
        hidden.activityInfo.exported = false;
        ResolveInfo suspended = new ResolveInfo("suspended.clock");
        suspended.activityInfo.applicationInfo.flags = android.content.pm.ApplicationInfo.FLAG_SUSPENDED;
        ResolveInfo bridge = new ResolveInfo("com.vendor.clock", "VendorAlias");
        bridge.activityInfo.targetActivity = "system.DateTimeSettings";
        // Reproduce the wrong destination even when Settings wins both system lookups.
        Context wrong = new Context();
        wrong.pm.defaults.put(show, system);
        wrong.pm.defaults.put(set, system);
        wrong.pm.handlers.put(show, Arrays.asList(system, new ResolveInfo("android", "ResolverActivity"),
                new ResolveInfo("com.android.systemui"), new ResolveInfo("launcher"), disabled, hidden,
                suspended, bridge, fake, new ResolveInfo(samsung)));
        wrong.pm.handlers.put(set, Arrays.asList(system, new ResolveInfo("com.vendor.voiceassistant")));
        Intent shown = run(wrong, CLOCK, samsung, 1);
        assert show.equals(shown.action) && shown.component.equals(samsung + ".AlarmList");

        // User-selected clocks win even when their package name is a brand.
        Context preferred = new Context();
        ResolveInfo first = new ResolveInfo("org.example.snooze");
        preferred.pm.defaults.put(show, first);
        preferred.pm.handlers.put(show, Arrays.asList(new ResolveInfo(google), first));
        preferred.pm.handlers.put(set, Arrays.asList(first));
        preferred.manager.next.entry = new android.app.PendingIntent();
        preferred.manager.next.entry.pkg = google;
        assert show.equals(run(preferred, CLOCK, "org.example.snooze", 1).action);

        assert preferred.manager.reads == 0;

        Context alias = new Context();
        alias.pm.defaults.put(show, bridge);
        alias.pm.installed.add("com.vendor.clock");
        assert !QuickIntents.open(alias, CLOCK) && alias.attempts.isEmpty();

        // A protected SHOW_ALARMS and a runtime denial both fall back to
        // that clock's explicit launcher, not another default handler.
        for (boolean guarded : new boolean[]{false, true}) {
            Context clock = new Context();
            ResolveInfo target = new ResolveInfo(google);
            if (guarded) target.activityInfo.permission = "com.android.alarm.permission.SET_ALARM";
            else clock.deny = show;
            clock.pm.defaults.put(show, target);
            clock.pm.handlers.put(show, Arrays.asList(new ResolveInfo(samsung)));
            clock.pm.installed.add(google);
            Intent entry = run(clock, CLOCK, google, guarded ? 1 : 2);
            assert entry.action.equals(Intent.ACTION_MAIN) && entry.component.equals(google + ".Home");
            assert Intent.CATEGORY_LAUNCHER.equals(entry.category);
        }

        Context setter = new Context();
        setter.pm.defaults.put(set, new ResolveInfo("oem.clock"));
        setter.pm.handlers.put(show, Arrays.asList(new ResolveInfo(google)));
        setter.pm.installed.add("oem.clock");
        assert run(setter, CLOCK, "oem.clock", 1).action.equals(Intent.ACTION_MAIN);

        for (String pkg : Arrays.asList("com.android.deskclock", samsung, google, "com.oplus.alarmclock",
                "com.vivo.alarmclock", "com.hihonor.deskclock")) {
            Context c = new Context();
            c.pm.installed.add(pkg);
            Intent i = run(c, CLOCK, pkg, 1);
            assert i.component.equals(pkg + ".Home");
        }

        for (int condition = 0; condition < 4; condition++) {
            Context c = new Context();
            c.pm.handlers.put(show, Arrays.asList(new ResolveInfo(google), new ResolveInfo(samsung)));
            android.app.PendingIntent alarm = new android.app.PendingIntent();
            alarm.pkg = condition == 1 ? "unrelated.reminders" : samsung;
            if (condition == 2) alarm.owner = new android.os.UserHandle();
            c.manager.denied = condition == 3;
            c.manager.next.entry = alarm;
            assert run(c, CLOCK, condition == 0 ? samsung : google, 1).action.equals(show);
        }

        // Even if query results are incomplete, package-targeted launcher
        // intents can still reach a public clock in the current profile.
        for (boolean thrown : new boolean[]{false, true}) {
            Context c = new Context();
            c.pm.restricted = thrown;
            c.limited = !thrown;
            Intent i = run(c, CLOCK, samsung, 2);
            for (Intent attempt : c.attempts) {
                assert Intent.ACTION_MAIN.equals(attempt.action);
                assert Intent.CATEGORY_LAUNCHER.equals(attempt.category);
                assert attempt.pkg != null;
            }
        }

        android.os.Build.VERSION.SDK_INT = 26;
        Context legacy = new Context();
        legacy.limited = true; // QUERY_ALL_PACKAGES does not exist on Oreo.
        assert !QuickIntents.open(legacy, CLOCK) && legacy.attempts.isEmpty();
        android.os.Build.VERSION.SDK_INT = 35;

        Context bad = new Context();
        bad.pm.defaults.put(show, system);
        bad.pm.handlers.put(set, Arrays.asList(system, new ResolveInfo("com.example.stopwatch")));
        bad.pm.main.put(samsung, new ResolveInfo("com.android.settings"));
        bad.pm.main.put(google, new ResolveInfo(google, "AlarmSettingsActivity"));
        assert !QuickIntents.open(bad, CLOCK);
        assert bad.attempts.isEmpty();
    }

    public static void main(String[] args) {
        clocks();
        // Other direct routes still work with empty package queries.
        run(new Context(), CAMERA, MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA, 1);
        run(new Context(), SETTINGS, Settings.ACTION_SETTINGS, 1);
        Intent calendar = run(new Context(), CALENDAR, Intent.ACTION_MAIN, 1);
        assert Intent.CATEGORY_APP_CALENDAR.equals(calendar.category);
        Intent speech = run(new Context(), VOICE, RecognizerIntent.ACTION_WEB_SEARCH, 1);
        assert Boolean.TRUE.equals(speech.extras.get(RecognizerIntent.EXTRA_WEB_SEARCH_ONLY));
        assert "web_search".equals(speech.extras.get(RecognizerIntent.EXTRA_LANGUAGE_MODEL));

        Context camera = new Context();
        camera.deny = MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA;
        camera.pm.handlers.put(MediaStore.ACTION_IMAGE_CAPTURE, Arrays.asList(new ResolveInfo("oem.camera")));
        camera.pm.installed.add("oem.camera");
        assert run(camera, CAMERA, "oem.camera", 2).action.equals(Intent.ACTION_MAIN);
        mainActivity(CAMERA, "com.android.camera2", null, 2);

        Context mic = new Context();
        mic.deny = RecognizerIntent.ACTION_WEB_SEARCH;
        Intent handsFree = run(mic, VOICE, RecognizerIntent.ACTION_VOICE_SEARCH_HANDS_FREE, 2);
        assert Boolean.TRUE.equals(handsFree.extras.get(RecognizerIntent.EXTRA_SECURE));
        Intent google = run(new Context(), VOICE, "com.google.android.googlequicksearchbox", 3);
        assert google.action.equals(Intent.ACTION_VOICE_COMMAND);

        Context time = new Context();
        time.deny = Intent.ACTION_MAIN;
        long before = System.currentTimeMillis();
        String uri = run(time, CALENDAR, Intent.ACTION_VIEW, 2).data.path;
        String prefix = "content://com.android.calendar/time/";
        assert uri.startsWith(prefix);
        long date = Long.parseLong(uri.substring(prefix.length()));
        assert date >= before && date <= System.currentTimeMillis();
        mainActivity(CALENDAR, "com.samsung.android.calendar", Intent.ACTION_VIEW, 3);
        mainActivity(SETTINGS, "com.android.settings", Settings.ACTION_SETTINGS, 2);

        for (Kind kind : Kind.values()) {
            Context empty = new Context();
            assert !QuickIntents.open(empty, kind);
            assert empty.attempts.isEmpty() == !EnumSet.of(CAMERA,VOICE,CALENDAR,SETTINGS).contains(kind);
        }
        assert !QuickIntents.open(null, CLOCK);
        assert !QuickIntents.open(new Context(), null);
        controls();
        System.out.println("QuickIntents OK: explicit clocks, OEM launchers, controls, restrictions and other actions");
    }
}""")


if __name__ == "__main__":
    with tempfile.TemporaryDirectory(prefix="quick-intents-") as tmp:
        root = Path(tmp)
        android(root)
        tests(root)
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", root, *root.glob("*.java"),
                        SOURCE / "QuickAction.java", SOURCE / "QuickIntents.java", SOURCE / "QuickControl.java"], check=True)
        subprocess.run(["java", "-ea", "-cp", root, "app.lawnchair.personal.QuickIntentsTest"], check=True)
