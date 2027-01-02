package app.lawnchair.personal;

import static app.lawnchair.personal.QuickAction.SLOTS;

import java.util.HashMap;
import java.util.Map;
import app.lawnchair.personal.QuickAction.Kind;
import app.lawnchair.personal.QuickAction.Icon;

/** Check the complete legacy order space and every visible insertion for totals 1–8. */
public final class QuickDraftTest {
    private static final long WORK = Integer.MAX_VALUE + 987L;
    private static final String SHORTCUT = QuickAction.shortcut(WORK, "org.mail", "new:message/📧").encode();
    private static final String APP = QuickAction.app(WORK, "org.browser/.Main").encode();

    private static Map<String, String> stored(QuickDraft draft) {
        Map<String, String> result = new HashMap<>();
        result.put(QuickDraft.ORDER, draft.order());
        result.put(QuickDraft.COUNT, Integer.toString(draft.count()));
        for (int i = 0; i < SLOTS; i++) {
            result.put(QuickDraft.key(draft.group(i)), draft.at(i).encode());
            if (draft.icon(i) != Icon.AUTO) result.put(QuickDraft.iconKey(draft.group(i)), draft.icon(i).name());
        }
        return result;
    }

    private static void migration(String order) {
        Map<String, String> legacy = new HashMap<>();
        legacy.put(QuickDraft.ORDER, order);
        legacy.put("slot_0", SHORTCUT);
        legacy.put("slot_1", "CLOCK");
        legacy.put("slot_2", "WIDGETS");
        legacy.put("slot_3", APP);
        QuickDraft initial = new QuickDraft(legacy::get, 0);
        assert initial.order().equals("4" + order + "567");
        assert initial.count() == 5 && initial.at(0).kind == Kind.GOOGLE;
        for (int i = 0; i < 4; i++) {
            int id = order.charAt(i) - '0';
            assert initial.group(i + 1) == id;
            assert initial.at(i + 1).encode().equals(legacy.get(QuickDraft.key(id)));
        }
        for (int i = 5; i < 8; i++) assert initial.at(i).kind == Kind.ADD;
        assert initial.unchangedSinceOpen(legacy::get);
        Map<String, String> migrated = stored(initial);
        assert stored(new QuickDraft(migrated::get, 0)).equals(migrated);
        assert !initial.unchangedSinceOpen(migrated::get);
        assert legacy.size() == 5 && legacy.get(QuickDraft.ORDER).equals(order);
        migrated.put("slot_5", "CAMERA");
        migrated.put("slot_6", "WIDGETS");
        migrated.put("slot_7", "VOICE");
        for (int total = 1; total <= SLOTS; total++) {
            migrated.put(QuickDraft.COUNT, Integer.toString(total));
            for (int from = 0; from < total; from++) {
                QuickDraft draft = new QuickDraft(migrated::get, from);
                assert draft.count() == total;
                assert draft.canMove(-1) == (from > 0);
                assert draft.canMove(1) == (from + 1 < total);
                assert !draft.canMove(0) && !draft.canMove(2);
                draft.moveTo(-1);
                draft.moveTo(total);
                draft.select(total);
                assert draft.selected() == from && stored(draft).equals(migrated);
                for (int to = 0; to < total; to++) {
                    StringBuilder expected = new StringBuilder(initial.order());
                    char id = expected.charAt(from);
                    expected.deleteCharAt(from).insert(to, id);
                    if (Math.abs(to - from) == 1) draft.move(to - from);
                    else draft.moveTo(to);
                    assert draft.order().equals(expected.toString());
                    assert draft.selected() == to && draft.group(to) == id - '0';
                    assert draft.unchangedSinceOpen(migrated::get);
                    Map<String, String> snapshot = stored(draft);
                    assert stored(new QuickDraft(snapshot::get, to)).equals(snapshot);
                    snapshot.put(QuickDraft.ORDER, initial.order());
                    assert snapshot.equals(migrated); // all eight values stay on their IDs
                    draft.moveTo(from);
                    assert draft.order().equals(initial.order());
                }
            }
        }
    }

    private static int permutations(String prefix, String rest) {
        if (rest.isEmpty()) {
            if (prefix.length() == 4) migration(prefix);
            else for (int i = 0; i < SLOTS; i++) assert QuickDraft.logical(prefix, i) == prefix.charAt(i) - '0';
            return 1;
        }
        int count = 0;
        for (int i = 0; i < rest.length(); i++)
            count += permutations(prefix + rest.charAt(i), rest.substring(0, i) + rest.substring(i + 1));
        return count;
    }

    static void icons() {
        Map<String, String> prefs = new HashMap<>();
        prefs.put("slot_0", APP);
        prefs.put("icon_0", "unknown");
        QuickDraft draft = new QuickDraft(prefs::get, 1);
        assert draft.at(1).serial == WORK && draft.icon(1) == Icon.AUTO;
        for (Icon value : Icon.values()) {
            assert !value.es.isEmpty() && !value.en.isEmpty();
            draft.icon(value);
            Map<String, String> saved = stored(draft);
            QuickDraft read = new QuickDraft(saved::get, 1);
            assert read.icon(1) == value && read.at(1).encode().equals(APP);
            assert saved.containsKey("icon_0") == (value != Icon.AUTO);
        }
        draft.icon(Icon.HEART);
        draft.select(0);
        draft.icon(Icon.SUN);
        draft.select(3);
        draft.icon(Icon.STAR);
        draft.moveTo(0);
        assert draft.icon(0) == Icon.STAR && draft.group(0) == 2 && draft.at(0).kind == Kind.WIDGETS;
        draft.resize(1);
        assert draft.unchangedSinceOpen(prefs::get) && prefs.get("icon_0").equals("unknown");
        Map<String, String> saved = stored(draft);
        draft = new QuickDraft(saved::get, 0);
        saved.put("icon_4", "MUSIC");
        assert !draft.unchangedSinceOpen(saved::get); // concurrent edit, hidden Google slot
        draft.resize(8);
        assert draft.icon(1) == Icon.SUN && draft.at(1).kind == Kind.GOOGLE;
        assert draft.icon(2) == Icon.HEART && draft.at(2).serial == WORK;
        draft.assign(QuickAction.of(Kind.CONTROLS));
        assert draft.icon(0) == Icon.STAR && draft.at(0).kind == Kind.CONTROLS;
        draft.assign(QuickAction.of(Kind.ADD));
        draft.icon(Icon.SUN);
        assert draft.icon(0) == Icon.AUTO && !stored(draft).containsKey("icon_2");
    }

    public static void main(String[] args) {
        icons();
        assert permutations("", "0123") == 24;
        assert permutations("", "01234567") == 40320;
        Map<String, String> prefs = new HashMap<>();
        QuickDraft draft = new QuickDraft(prefs::get, 2);
        assert draft.count() == 5 && draft.order().equals("40123567");
        assert draft.at(0).kind == Kind.GOOGLE && draft.at(1).kind == Kind.APPS;
        assert draft.at(2).kind == Kind.CAMERA && draft.at(3).kind == Kind.WIDGETS && draft.at(4).kind == Kind.ADD;
        for (String bad : new String[]{null, "", "012", "0122", "4012", "0:23", "12340",
                "01234560", "12345678", "0123456 ", "012345670"}) {
            for (int i = 0; i < SLOTS; i++) assert QuickDraft.logical(bad, i) == draft.group(i);
        }
        for (String bad : new String[]{null, "", "0", "9", "-5", "01", "4 ", "x"})
            assert QuickDraft.visibleCount(bad) == 5;

        // Google is an ordinary action. Moving or replacing it doesn't pin a new copy.
        draft.select(0);
        draft.assign(QuickAction.of(Kind.ADD));
        draft.resize(Integer.MAX_VALUE);
        assert draft.count() == 8;
        for (int i = 0; i < SLOTS; i++) assert draft.at(i).kind != Kind.GOOGLE;
        draft.select(7);
        draft.assign(QuickAction.of(Kind.GOOGLE));
        draft.moveTo(0);
        assert draft.at(0).kind == Kind.GOOGLE && draft.group(0) == 7 && draft.group(1) == 4;
        draft.select(7);
        draft.assign(QuickAction.decode(7, SHORTCUT));
        draft.select(6);
        draft.assign(QuickAction.decode(6, APP));
        String order = draft.order();
        draft.resize(Integer.MIN_VALUE);
        assert draft.selected() == 0 && draft.count() == 1 && draft.order().equals(order);
        assert prefs.isEmpty(); // cancellation never writes the draft
        prefs = stored(draft);
        QuickDraft reopened = new QuickDraft(prefs::get, 7);
        assert reopened.count() == 1 && reopened.selected() == 0;
        reopened.resize(8);
        assert reopened.order().equals(order) && reopened.at(0).kind == Kind.GOOGLE;
        assert reopened.at(6).serial == WORK && reopened.at(6).encode().equals(APP);
        assert reopened.at(7).serial == WORK && reopened.at(7).encode().equals(SHORTCUT);
        assert reopened.unchangedSinceOpen(prefs::get);
        for (String key : prefs.keySet()) {
            Map<String, String> other = new HashMap<>(prefs);
            other.remove(key); // includes order, count, and every hidden action
            assert !reopened.unchangedSinceOpen(other::get);
        }
        prefs.put(QuickDraft.COUNT, "2");
        assert !reopened.unchangedSinceOpen(prefs::get);
        System.out.println("QuickDraft OK: 24 migrations, 40320 orders, 4896 insertions, resize, profiles and stale saves");
    }
}
