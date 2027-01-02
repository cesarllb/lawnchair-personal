package app.lawnchair.personal;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import static app.lawnchair.personal.StackFlow.*;
import static app.lawnchair.personal.StackFlow.Result.*;

public class StackFlowTest {
    static final int BASE = 42;
    static final List<Integer> empty = new ArrayList<>();

    static StackFlow begin(boolean home) {
        StackFlow flow = new StackFlow();
        flow.start(71, BASE, empty, home);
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

    public static void main(String[] args) {
        // Most frequent path: only the original on the desktop. Android already
        // bound the new ID and can return RESULT_OK with no intent extras.
        for (int returned : new int[]{0, 71}) {
            StackFlow f = recreate(begin(false));
            assert f.result(PICK, true, returned, false, true) == VERIFY;
            assert f.verify(false);
            List<Integer> second = f.append(BASE, empty);
            assert empty.isEmpty() && second.equals(Arrays.asList(71));
            assert f.clear() == 71 && f.stage == IDLE;
            assert f.result(PICK, true, returned, false, true) == IGNORE;
            f.start(72, BASE, second, false);
            assert f.result(PICK, true, 72, true, true) == VERIFY;
            assert !f.verify(true) && f.stage == CONFIGURE;
            f = recreate(f);
            assert f.result(CONFIGURE, true, 0, false, true) == VERIFY;
            assert f.verify(true) && f.append(BASE, second).equals(Arrays.asList(71,72));
        }
        // Provider-only results need binding. Required configuration happens once.
        for (int picker : new int[]{PICK, HOME}) {
            StackFlow f = begin(picker == HOME);
            assert f.result(picker, true, 0, true, false) == BIND_PROVIDER;
            assert f.result(picker, true, 0, true, false) == IGNORE;
            assert f.result(BIND, true, 71, false, true) == VERIFY;
            assert !f.verify(true) && f.stage == CONFIGURE;
            assert f.result(CONFIGURE, false, 0, false, true) == CANCEL;
            assert f.clear() == 71 && f.clear() == 0;
            f.start(74, BASE, empty, picker == HOME);
            assert f.result(picker, false, BASE, false, false) == CANCEL;
            assert f.clear() == 74;
        }
        StackFlow f = begin(false);
        assert f.result(BIND, true, 71, false, true) == IGNORE;
        assert f.result(PICK, true, BASE, false, true) == INVALID;
        assert f.clear() == 71;
        rejects(() -> f.start(BASE, BASE, empty, false));
        rejects(() -> f.start(71, BASE, Arrays.asList(71), true));
        f.start(75, BASE, empty, true);
        assert f.result(HOME, true, 0, false, false) == INVALID;
        assert f.clear() == 75;
        f.start(79, BASE, empty, false);
        rejects(() -> f.start(80, BASE, empty, false));
        rejects(() -> f.append(BASE, empty));
        assert f.result(PICK, true, 79, false, false) == VERIFY; // delayed provider
        assert f.verify(false);
        rejects(() -> f.append(BASE, Arrays.asList(78,79)));
        List<Integer> six = Arrays.asList(51,52,53,54,55,56);
        List<Integer> seven = f.append(BASE, six);
        assert six.size() == 6 && seven.size() + 1 == LIMIT;
        rejects(() -> f.append(BASE, Arrays.asList(61,62,63,64,65,66,67)));
        f.clear();
        rejects(() -> f.start(80, BASE, seven, false));
        System.out.println("System and Home pickers, second page, configuration, cancellation, stale IDs and capacity OK");
    }
}
