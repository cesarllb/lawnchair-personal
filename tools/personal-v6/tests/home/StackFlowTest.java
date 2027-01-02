package app.lawnchair.personal;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import static app.lawnchair.personal.StackFlow.*;
import static app.lawnchair.personal.StackFlow.Result.*;

public class StackFlowTest {
    static final int BASE = 42;
    static final List<Integer> empty = new ArrayList<>();

    static StackFlow begin(int picker) {
        StackFlow flow = new StackFlow();
        flow.start(71, BASE, empty);
        assert flow.stage == HOME;
        if (picker == LOCAL) flow.stage = LOCAL;
        return flow;
    }

    static StackFlow recreate(StackFlow flow) {
        StackFlow restored = new StackFlow();
        restored.id = flow.id;
        restored.stage = flow.stage;
        return restored;
    }

    static void rejects(Runnable action) {
        try { action.run(); throw new AssertionError("Invalid operation succeeded"); }
        catch (IllegalStateException expected) { }
    }

    static void groups() {
        StackChoices<Integer> choices = new StackChoices<>(Arrays.asList(
                new StackChoices.Row<>("notes", "Notes", "New note", 4),
                new StackChoices.Row<>("time.two", "Clock", "Alarm", 3),
                new StackChoices.Row<>("time.one", "Clock", "Digital", 2),
                new StackChoices.Row<>("time.one", "Clock", "Analog", 1)));
        List<StackChoices.Row<Integer>> rows = choices.rows("");
        assert rows.size() == 3 && rows.get(0).pkg.equals("time.one");
        assert rows.get(1).pkg.equals("time.two") && rows.get(2).app.equals("Notes");
        assert rows.get(0).widget == null && rows.get(0).label.endsWith("2");
        choices.toggle("time.one");
        rows = choices.rows("");
        assert rows.size() == 5 && rows.get(1).widget == 1 && rows.get(2).widget == 2;
        assert choices.rows(" cLOck ").size() == 5;
        assert choices.rows("digit").get(1).widget == 2;
        assert choices.rows("time.two").get(1).widget == 3;
        assert choices.rows("new note").get(1).widget == 4;
        assert choices.rows("missing").isEmpty() && choices.rows("").size() == 5;
        choices.toggle("time.one");
        assert choices.rows("").size() == 3;
    }

    public static void main(String[] args) {
        groups();
        for (int picker : new int[]{HOME, LOCAL}) {
            StackFlow f = recreate(begin(picker));
            assert f.result(601, true, 71, true) == IGNORE;
            assert f.result(picker, true, 0, true) == BIND_PROVIDER;
            assert f.result(picker, true, 0, true) == IGNORE;
            f = recreate(f);
            assert f.result(BIND, true, 71, false) == VERIFY;
            assert f.verify(false);
            List<Integer> second = f.append(BASE, empty);
            assert empty.isEmpty() && second.equals(Arrays.asList(71));
            assert f.clear() == 71 && f.stage == IDLE;
            assert f.result(BIND, true, 71, false) == IGNORE;

            // Already authorized hosts still configure the provider exactly once.
            f = begin(picker);
            assert f.result(picker, true, 0, true) == BIND_PROVIDER;
            f.stage = CHECK_BOUND;
            assert !f.verify(true) && f.stage == CONFIGURE;
            f = recreate(f);
            assert f.result(CONFIGURE, true, 0, false) == VERIFY;
            assert f.verify(true) && f.append(BASE, empty).equals(second);

            f = begin(picker);
            assert f.result(picker, false, 0, false) == CANCEL;
            assert f.clear() == 71 && f.clear() == 0;
            f = begin(picker);
            assert f.result(picker, true, 0, false) == INVALID;
            assert f.result(picker, true, BASE, true) == INVALID;
            assert f.result(picker, true, 0, true) == BIND_PROVIDER;
            assert f.result(BIND, true, 77, false) == INVALID;
            assert f.result(BIND, false, 0, false) == CANCEL;
            assert f.clear() == 71;

            f = begin(picker);
            assert f.result(picker, true, 0, true) == BIND_PROVIDER;
            assert f.result(BIND, true, 0, false) == VERIFY;
            assert !f.verify(true);
            assert f.result(CONFIGURE, false, 0, false) == CANCEL;
            assert f.clear() == 71;
        }
        StackFlow f = begin(HOME);
        assert f.result(BIND, true, 71, false) == IGNORE;
        assert f.clear() == 71;
        rejects(() -> f.start(BASE, BASE, empty));
        rejects(() -> f.start(71, BASE, Arrays.asList(71)));
        f.start(79, BASE, empty);
        rejects(() -> f.start(80, BASE, empty));
        rejects(() -> f.append(BASE, empty));
        assert f.result(HOME, true, 0, true) == BIND_PROVIDER;
        assert f.result(BIND, true, 79, false) == VERIFY;
        assert f.verify(false);
        rejects(() -> f.append(BASE, Arrays.asList(78,79)));
        List<Integer> six = Arrays.asList(51,52,53,54,55,56);
        List<Integer> seven = f.append(BASE, six);
        assert six.size() == 6 && seven.size() + 1 == LIMIT;
        rejects(() -> f.append(BASE, Arrays.asList(61,62,63,64,65,66,67)));
        f.clear();
        rejects(() -> f.start(80, BASE, seven));
        System.out.println("Launcher and grouped fallback, search, binding, rotation, cancellation, stale IDs and capacity OK");
    }
}
