"""Exercise the real dock presets and popup's draft with delayed DataStore events."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

src = Path(__file__).resolve().parents[2] / "dock/java/app/lawnchair/personal"

with TemporaryDirectory() as directory:
    tmp = Path(directory)
    adapter = tmp / "PreferenceAdapter.java"
    adapter.write_text("""
package app.lawnchair.preferences;
public interface PreferenceAdapter<T> {
    interface State<V> { V getValue(); }
    State<T> getState();
    void onChange(T v);
}
""")
    test = tmp / "TestLayout.java"
    test.write_text("""
package app.lawnchair.personal;
import app.lawnchair.preferences.PreferenceAdapter;
import app.lawnchair.personal.DockLayout.Preset;
import java.util.*;

public class TestLayout {
    static int writes;
    static final List<Runnable> queue = new ArrayList<>();
    static class Value<T> implements PreferenceAdapter<T> {
        T value;
        Value(T value) { this.value = value; }
        public State<T> getState() { return () -> value; }
        public void onChange(T v) {
            writes++;
            if (v instanceof Float) queue.add(() -> value = v);
            else value = v;
        }
    }
    static void flush() {
        for (Runnable r : queue) r.run();
        queue.clear();
    }
    final Value<Boolean> background = new Value<>(false), floating = new Value<>(false);
    final Value<Float> radius = new Value<>(18.25f), space = new Value<>(.35f), indicator = new Value<>(.7f);
    final Value<Integer> left = new Value<>(23), right = new Value<>(10), top = new Value<>(41), bottom = new Value<>(8);
    DockLayout.Settings open() {
        return new DockLayout.Settings(background, floating, radius, left, top, right, bottom, space, indicator);
    }
    static void modify(DockLayout draft) {
        draft.space = 1.7f;
        draft.indicator = 0;
        draft.radius = 100;
        draft.floating = true;
        draft.left = 0; draft.right = 99; draft.top = 100; draft.bottom = 37;
    }
    void run(float density) {
        writes = 0;
        DockLayout initial = open().read();
        // Sliders change an isolated copy. Back, Cancel and detachment discard it.
        modify(open().read());
        flush();
        assert initial.matches(open().read()) && indicator.value == .7f && !background.value;
        open().save(initial, open().read());
        assert writes == 0;
        // Altering just the workspace indicator must leave a hidden background hidden.
        DockLayout draft = open().read();
        draft.indicator = .4f;
        open().save(initial, draft);
        flush();
        assert !background.value && writes == 1 && indicator.value == .4f;
        assert radius.value == 18.25f && space.value == .35f;
        DockLayout before = open().read();
        modify(draft);
        open().save(before, draft);
        flush();
        assert background.value && floating.value && space.value == 1.7f && indicator.value == 0;
        assert left.value == 0 && right.value == 99 && top.value == 100 && bottom.value == 37;
        assert open().read().matches(draft);
        for (Preset a : Preset.values()) {
            for (Preset b : Preset.values()) {
                background.value = false;
                indicator.value = .7f;
                open().apply(a, density);
                flush();
                assert background.value && indicator.value == .7f;
                assert open().read().matches(a.layout(density));
                // Revert a rapid second selection before either new float value was published.
                open().apply(b, density);
                open().apply(a, density);
                flush();
                DockLayout result = open().read();
                for (Preset p : Preset.values()) assert result.matches(p.layout(density)) == (p == a);
                assert result.indicator == .7f;
                assert result.floating == (a != Preset.PANEL);
                int padding = a == Preset.COMPACT ? Math.round(4 * density) : 0;
                assert result.left == padding && result.right == padding;
                assert result.top == result.bottom;
                assert result.top == (a == Preset.COMPACT ? Math.round(2 * density) : 0);
                DockShape box = new DockShape();
                box.update(288, 120, 1, result.floating, result.radius, 24, 8, 264, 82,
                        0, 0, 0, 14, Math.round(result.left / density), Math.round(result.top / density),
                        Math.round(result.right / density), Math.round(result.bottom / density));
                assert box.left <= 24 && box.right >= 264 && box.top <= 8 && box.bottom >= 82;
                assert (box.bottomRadius == 0) == (a == Preset.PANEL);
                if (a == Preset.CAPSULE) assert box.topRadius == (box.bottom - box.top) / 2;
            }
        }
    }
    public static void main(String[] args) {
        for (float d : new float[]{.75f, 1f, 1.5f, 2.625f, 3f, 4f}) new TestLayout().run(d);
        System.out.println("Dock layout: cancel, save, 96 rapid preset pairs and background bounds OK");
    }
}
""")
    run(["javac", "--release", "8", "-Xlint:-options", "-d", directory, adapter,
         src / "DockLayout.java", src / "DockShape.java", test], check=True)
    run(["java", "-ea", "-cp", directory, "app.lawnchair.personal.TestLayout"], check=True)
