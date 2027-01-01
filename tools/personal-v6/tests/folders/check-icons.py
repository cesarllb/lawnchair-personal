"""Exercise the wheel's real icon loader and band geometry on the JVM."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

source = Path(__file__).resolve().parents[2] / 'folders/java/app/lawnchair/personal'

with TemporaryDirectory() as out:
    def stub(name, body):
        file = Path(out, *name.split('.')).with_suffix('.java')
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text('package ' + name.rsplit('.', 1)[0] + ';\n' + body, encoding='utf-8')

    base = 'com.android.launcher3.'
    stub('android.content.Context', 'public class Context {}')
    stub('android.graphics.drawable.Drawable', '''
public class Drawable {
    public final int user;
    public final boolean low;
    public Drawable(int user, boolean low) { this.user = user; this.low = low; }
}''')
    stub(base + 'icons.cache.CacheLookupFlag', '''
public class CacheLookupFlag {
    final boolean low;
    public CacheLookupFlag(boolean low) { this.low = low; }
    public boolean isVisuallyLessThan(CacheLookupFlag other) { return low && !other.low; }
}''')
    stub(base + 'LauncherSettings', '''
import com.android.launcher3.icons.cache.CacheLookupFlag;
public class LauncherSettings {
    public static class Favorites {
        public static final CacheLookupFlag DESKTOP_ICON_FLAG = new CacheLookupFlag(false);
    }
}''')
    stub(base + 'model.data.WorkspaceItemInfo', '''
import android.graphics.drawable.Drawable;
import com.android.launcher3.icons.cache.CacheLookupFlag;
public class WorkspaceItemInfo {
    public final int user;
    public boolean low = true;
    public WorkspaceItemInfo(int user) { this.user = user; }
    public CacheLookupFlag getMatchingLookupFlag() { return new CacheLookupFlag(low); }
    public Drawable newIcon(android.content.Context c) { return new Drawable(user, low); }
}''')
    stub(base + 'util.CancellableTask', '''
public class CancellableTask<T> {
    public boolean cancelled;
    public void cancel() { cancelled = true; }
}''')
    stub(base + 'LauncherAppState', '''
import com.android.launcher3.icons.cache.CacheLookupFlag;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import com.android.launcher3.util.CancellableTask;
import java.util.ArrayList;
public class LauncherAppState {
    public interface Receiver { void reapplyItemInfo(WorkspaceItemInfo item); }
    public static class Job extends CancellableTask<Object> {
        public final WorkspaceItemInfo item;
        public final Receiver receiver;
        Job(WorkspaceItemInfo item, Receiver receiver) { this.item = item; this.receiver = receiver; }
        // Deliberately deliver even after cancellation to simulate an already queued reply.
        public void finish() { item.low = false; receiver.reapplyItemInfo(item); }
    }
    public static final ArrayList<Job> jobs = new ArrayList<>();
    public static LauncherAppState getInstance(android.content.Context c) { return new LauncherAppState(); }
    public LauncherAppState getIconCache() { return this; }
    public Job updateIconInBackground(Receiver receiver, WorkspaceItemInfo item, CacheLookupFlag flag) {
        assert flag == LauncherSettings.Favorites.DESKTOP_ICON_FLAG;
        Job job = new Job(item, receiver);
        jobs.add(job);
        return job;
    }
}''')
    stub('android.graphics.Paint', '''
public class Paint {
    public static final int ANTI_ALIAS_FLAG = 1;
    public enum Style { STROKE }
    Style style;
    float width;
    int color;
    public Paint(int flags) {}
    public void setStyle(Style style) { this.style = style; }
    public void setStrokeWidth(float width) { this.width = width; }
    public void setColor(int color) { this.color = color; }
}''')
    stub('android.graphics.Canvas', '''
public class Canvas {
    public float min = Float.MAX_VALUE, max;
    public void drawCircle(float cx, float cy, float radius, Paint p) {
        assert cx == 120 && cy == 180 && p.style == Paint.Style.STROKE;
        assert p.width > 0 && (p.color >>> 24) > 0;
        min = Math.min(min, radius - p.width / 2);
        max = Math.max(max, radius + p.width / 2);
    }
}''')
    stub('app.lawnchair.personal.CheckIcons', '''
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import java.util.ArrayList;
import static com.android.launcher3.LauncherAppState.jobs;

public class CheckIcons {
    static void icons() {
        Context context = new Context();
        WorkspaceItemInfo home = new WorkspaceItemInfo(0), work = new WorkspaceItemInfo(10);
        ArrayList<Drawable> shown = new ArrayList<>();
        FolderIcons slot = new FolderIcons();
        slot.bind(context, home, shown::add);
        assert shown.size() == 1 && shown.get(0).low && jobs.get(0).item == home;
        slot.bind(context, work, shown::add);
        assert jobs.get(0).cancelled && jobs.get(1).item == work;
        jobs.get(0).finish();
        jobs.get(1).receiver.reapplyItemInfo(home);
        assert shown.size() == 2 && shown.get(1).user == 10 : "Wrong profile";
        jobs.get(1).finish();
        assert shown.size() == 3 && !shown.get(2).low && shown.get(2).user == 10;
        slot.bind(context, home, shown::add);
        assert jobs.size() == 2 && !jobs.get(1).cancelled && !shown.get(3).low : "Already loaded";

        home.low = true;
        slot.bind(context, home, shown::add);
        slot.bind(context, work, shown::add);
        slot.bind(context, home, shown::add);
        assert jobs.get(2).cancelled && jobs.get(3).item == home;
        jobs.get(2).finish();
        assert shown.size() == 7 : "Old generation delivered after rotating back";
        slot.clear();
        assert jobs.get(3).cancelled;
        jobs.get(3).finish();
        assert shown.size() == 7 : "Late callback after closing";
    }

    static int bands() {
        WheelBand band = new WheelBand();
        int checked = 0;
        for (float density : new float[]{.75f, 1, 1.5f, 2, 2.7f, 3, 4}) {
            for (int n = 2; n <= OrbitLayout.LIMIT; n++) {
                for (int dp = 128; dp <= 480; dp += 2) {
                    int width = Math.round(dp * density);
                    OrbitLayout ring = OrbitLayout.fit(n, density, width, width, 0, 0);
                    if (ring == null) continue;
                    float button = ring.size * (21f / 48f);
                    float half = ring.size * .5f - Math.round(4 * density);
                    float edge = ring.radius - (float) Math.sqrt(2) * half;
                    Canvas canvas = new Canvas();
                    band.draw(canvas, 120, 180, button, edge);
                    assert canvas.max > canvas.min : "Missing band";
                    assert canvas.min > button && canvas.max < edge : "Band overlaps a touch icon";
                    checked++;
                }
            }
        }
        assert checked > 0;
        return checked;
    }

    public static void main(String[] args) {
        icons();
        System.out.println("Folder icon upgrades, profiles, rotation, cancellation and " + bands() + " bands OK");
    }
}''')
    run(['javac', '--release', '8', '-Xlint:-options', '-encoding', 'UTF-8', '-d', out,
         *Path(out).rglob('*.java'), source / 'FolderIcons.java', source / 'OrbitLayout.java',
         source / 'WheelBand.java'], check=True)
    run(['java', '-ea', '-cp', out, 'app.lawnchair.personal.CheckIcons'], check=True)
