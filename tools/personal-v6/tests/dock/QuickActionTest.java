package app.lawnchair.personal;

import app.lawnchair.personal.QuickAction.Kind;
import java.util.HashMap;
import java.util.Map;

/** Run with javac QuickAction.java QuickActionTest.java -d OUT, then java -ea. */
public final class QuickActionTest {
    public static void main(String[] args) {
        Map<Integer, String> stored = new HashMap<>();
        Kind[] defaults = {Kind.APPS, Kind.CAMERA, Kind.WIDGETS, Kind.ADD};
        assert defaults.length == QuickAction.SLOTS;
        for (int slot = 0; slot < defaults.length; slot++) {
            assert QuickAction.decode(slot, stored.get(slot)).kind == defaults[slot];
        }
        for (Kind kind : Kind.values()) {
            assert !kind.label(true).isEmpty() && !kind.label(false).isEmpty();
            if (kind != Kind.APP) {
                stored.put(2, QuickAction.of(kind).encode());
                assert QuickAction.decode(2, stored.get(2)).kind == kind;
            }
        }
        String id = "org.example/org.example.Start";
        long work = Integer.MAX_VALUE + 123L;
        stored.put(0, QuickAction.app(0, id).encode());
        stored.put(1, QuickAction.app(work, id).encode());
        assert !stored.get(0).equals(stored.get(1));
        assert QuickAction.decode(0, stored.get(0)).serial == 0;
        QuickAction app = QuickAction.decode(1, stored.get(1));
        assert app.kind == Kind.APP && app.serial == work && app.component.equals(id);
        stored.put(0, QuickAction.of(Kind.WIDGETS).encode());
        assert QuickAction.decode(1, stored.get(1)).encode().equals(app.encode());
        for (String bad : new String[]{"APP", "APP:", "APP:-4:pkg/App", "APP:not-an-id:pkg/App",
                "APP:1:pkg", "APP:7:/something", "APP:0:pkg/", "", "Unknown", "CAMERA:fake"}) {
            assert QuickAction.decode(1, bad).kind == Kind.ADD : bad;
        }
        System.out.println("Quick slots, defaults, profile IDs, action round trips and safe fallback OK");
    }
}
