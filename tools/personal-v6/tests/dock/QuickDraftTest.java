package app.lawnchair.personal;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import app.lawnchair.personal.QuickAction.Kind;

/** Exercise migration, slot ownership and every permutation of the four shortcuts. */
public final class QuickDraftTest {
    static final Set<String> permutations = new HashSet<>();
    static Map<String, String> stored(QuickDraft draft) {
        Map<String, String> result = new HashMap<>();
        result.put(QuickDraft.ORDER, draft.order());
        for (int i = 0; i < 4; i++) result.put(QuickDraft.key(draft.group(i)), draft.at(i).encode());
        return result;
    }

    static void check(Map<String, String> original, Map<String, String> prefs) {
        String order = prefs.get(QuickDraft.ORDER);
        if (!permutations.add(order)) return;
        for (int pos = 0; pos < 4; pos++) {
            for (int move : new int[]{-1, 1}) {
                QuickDraft edit = new QuickDraft(prefs::get, pos);
                assert stored(edit).equals(prefs);
                int id = edit.group(pos);
                assert QuickDraft.logical(order, pos) == id;
                assert edit.at(pos).encode().equals(original.get(QuickDraft.key(id)));
                boolean allowed = pos + move >= 0 && pos + move < 4;
                assert edit.canMove(move) == allowed;
                edit.move(move);
                assert edit.selected() == (allowed ? pos + move : pos);
                assert edit.group(edit.selected()) == id; // widget host follows the item
                assert edit.unchangedSinceOpen(prefs::get);
                check(original, stored(edit));
                if (allowed) edit.move(-move);
                assert stored(edit).equals(prefs);
                edit.assign(QuickAction.of(Kind.ADD));
                for (int i = 0; i < 4; i++) {
                    String key = QuickDraft.key(i);
                    assert stored(edit).get(key).equals(i == id ? "ADD" : original.get(key));
                }
            }
        }
    }

    public static void main(String[] args) {
        Map<String, String> prefs = new HashMap<>();
        QuickDraft draft = new QuickDraft(prefs::get, 2);
        assert draft.at(0).kind == Kind.APPS && draft.at(1).kind == Kind.CAMERA;
        assert draft.at(2).kind == Kind.WIDGETS && draft.at(3).kind == Kind.ADD;
        for (String invalid : new String[]{null, "", "012", "0122", "4012", "0:23", "12340"}) {
            for (int i = 0; i < 4; i++) assert QuickDraft.logical(invalid, i) == i;
        }
        draft.move(-1);
        draft.assign(QuickAction.of(Kind.CLOCK));
        assert prefs.isEmpty(); // Back without saving
        assert new QuickDraft(prefs::get, 2).at(2).kind == Kind.WIDGETS;
        prefs.put("slot_0", QuickAction.shortcut(12, "org.mail", "new:message/📧").encode());
        prefs.put("slot_1", "CLOCK");
        prefs.put("slot_2", "WIDGETS");
        prefs.put("slot_3", QuickAction.app(5, "org.browser/.Main").encode());
        assert !draft.unchangedSinceOpen(prefs::get);
        QuickDraft original = new QuickDraft(prefs::get, 0);
        assert original.order().equals("0123") && original.at(1).kind == Kind.CLOCK;
        prefs.put(QuickDraft.ORDER, "3102");
        assert !original.unchangedSinceOpen(prefs::get);
        check(prefs, prefs);
        assert permutations.size() == 24;
        System.out.println("Quick draft OK: 24 orders, 192 moves, widget hosts, profiles, migration, cancel and stale state");
    }
}
