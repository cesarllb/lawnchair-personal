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
        CATEGORY_APP_CALENDAR = "android.intent.category.APP_CALENDAR";

    public final String action;
    public final Map<String,Object> extras = new HashMap<>();
    public String pkg, category;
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
public class Settings { public static final String ACTION_SETTINGS = "android.settings.SETTINGS"; }""")
    stub(folder, "android.speech.RecognizerIntent", """
public class RecognizerIntent {
    public static final String ACTION_WEB_SEARCH = "android.speech.action.WEB_SEARCH",
        ACTION_VOICE_SEARCH_HANDS_FREE = "android.speech.action.VOICE_SEARCH_HANDS_FREE",
        EXTRA_LANGUAGE_MODEL = "android.speech.extra.LANGUAGE_MODEL", LANGUAGE_MODEL_WEB_SEARCH = "web_search",
        EXTRA_WEB_SEARCH_ONLY = "android.speech.extra.WEB_SEARCH_ONLY",
        EXTRA_SECURE = "android.speech.extras.EXTRA_SECURE";
}""")
    stub(folder, "android.content.pm.ActivityInfo", """
public class ActivityInfo {
    public String packageName;
    public boolean enabled = true, exported = true;
}""")
    stub(folder, "android.content.pm.ResolveInfo", """
public class ResolveInfo {
    public final ActivityInfo activityInfo = new ActivityInfo();
    public ResolveInfo(String name) { activityInfo.packageName = name; }
}""")
    stub(folder, "android.content.pm.PackageManager", """
import android.content.Intent;
import java.util.*;
public class PackageManager {
    public boolean restricted;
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
    public PackageManager getPackageManager() { return pm; }
    public String getPackageName() { return "launcher"; }
    public void startActivity(Intent i) {
        assert i.flags == Intent.FLAG_ACTIVITY_NEW_TASK;
        // Never create alarms, or invoke a camera flow that needs a result receiver.
        assert !AlarmClock.ACTION_SET_ALARM.equals(i.action);
        assert !MediaStore.ACTION_IMAGE_CAPTURE.equals(i.action);
        attempts.add(i);
        String target = i.pkg != null ? i.pkg : i.action;
        if (target.equals(deny)) throw new SecurityException();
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

    public static void main(String[] args) {
        // Success must not depend on seeing any installed packages.
        run(new Context(), CLOCK, AlarmClock.ACTION_SHOW_ALARMS, 1);
        run(new Context(), CAMERA, MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA, 1);
        run(new Context(), SETTINGS, Settings.ACTION_SETTINGS, 1);
        Intent calendar = run(new Context(), CALENDAR, Intent.ACTION_MAIN, 1);
        assert Intent.CATEGORY_APP_CALENDAR.equals(calendar.category);
        Intent speech = run(new Context(), VOICE, RecognizerIntent.ACTION_WEB_SEARCH, 1);
        assert Boolean.TRUE.equals(speech.extras.get(RecognizerIntent.EXTRA_WEB_SEARCH_ONLY));
        assert "web_search".equals(speech.extras.get(RecognizerIntent.EXTRA_LANGUAGE_MODEL));

        // SHOW_ALARMS may be missing or protected. Try the clock or its launcher.
        run(new Context(), CLOCK, Intent.ACTION_QUICK_CLOCK, 2);
        Context clock = new Context();
        clock.deny = AlarmClock.ACTION_SHOW_ALARMS;
        ResolveInfo hidden = new ResolveInfo("private"), disabled = new ResolveInfo("disabled");
        hidden.activityInfo.exported = false;
        disabled.activityInfo.enabled = false;
        clock.pm.handlers.put(AlarmClock.ACTION_SHOW_ALARMS, Arrays.asList(hidden, disabled,
                new ResolveInfo("launcher"), new ResolveInfo("blocked"), new ResolveInfo("gone")));
        clock.pm.handlers.put(AlarmClock.ACTION_SET_ALARM, Arrays.asList(
                new ResolveInfo("gone"), new ResolveInfo("oem.clock")));
        clock.pm.installed.add("oem.clock");
        assert run(clock, CLOCK, "oem.clock", 3).action.equals(Intent.ACTION_MAIN);
        assert clock.pm.lookedUp.equals(Arrays.asList("blocked", "gone", "oem.clock"));
        mainActivity(CLOCK, "com.sec.android.app.clockpackage", AlarmClock.ACTION_SHOW_ALARMS, 3);
        mainActivity(CLOCK, "com.google.android.deskclock", null, 3);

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
            assert empty.attempts.isEmpty() == !EnumSet.of(CLOCK,CAMERA,VOICE,CALENDAR,SETTINGS).contains(kind);
        }
        assert !QuickIntents.open(null, CLOCK);
        assert !QuickIntents.open(new Context(), null);
        System.out.println("QuickIntents OK: 5 direct routes, denied/missing activities, package fallbacks, no setters");
    }
}""")


if __name__ == "__main__":
    with tempfile.TemporaryDirectory(prefix="quick-intents-") as tmp:
        root = Path(tmp)
        android(root)
        tests(root)
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", root, *root.glob("*.java"),
                        SOURCE / "QuickAction.java", SOURCE / "QuickIntents.java"], check=True)
        subprocess.run(["java", "-ea", "-cp", root, "app.lawnchair.personal.QuickIntentsTest"], check=True)
