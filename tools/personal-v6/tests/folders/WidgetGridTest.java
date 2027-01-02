package app.lawnchair.personal;

import java.util.Arrays;
import java.util.Random;

import static app.lawnchair.personal.WidgetGrid.*;

/** Run with java -ea. No Android SDK or launcher stubs are required. */
public final class WidgetGridTest {
    private static int checked;

    private static void verify(Box[] boxes) {
        int bottom = 0;
        Box[] restored = new Box[boxes.length];
        for (int i = 0; i < boxes.length; i++) {
            Box b = boxes[i];
            assert b != null && b.x >= 0 && b.w >= 4 && b.x + b.w <= 12;
            assert b.y >= 0 && b.y % 8 == 0 && b.h % 8 == 0 && b.h >= 96 && b.h <= 816;
            for (int j = 0; j < i; j++) {
                Box a = boxes[j];
                assert a.x + a.w <= b.x || b.x + b.w <= a.x
                        || a.y + a.h + 8 <= b.y || b.y + b.h + 8 <= a.y;
            }
            bottom = Math.max(bottom, b.y + b.h);
            String text = encode(b, 101 + i);
            assert text != null && decode(text, 102 + i) == null;
            restored[i] = decode(text, 101 + i);
            assert b.equals(restored[i]) && b.hashCode() == restored[i].hashCode();
        }
        assert height(boxes) == bottom && bottom <= END;
        // Reopening fully saved layouts must not reinterpret provider suggestions.
        assert Arrays.equals(boxes, arrange(restored, new int[boxes.length]));
        checked++;
    }

    private static void legacyAndBounds() {
        assert COLS == 12 && GAP == 8 && STEP == 8 && MIN_H == 96 && MAX_H == 816 && END == 5760;
        verify(arrange(new Box[0], new int[0]));
        int[] defaults = {264, 412, 816};
        Box[] auto = arrange(null, defaults);
        assert Arrays.equals(auto, new Box[]{new Box(0, 0, 12, 264),
                new Box(0, 272, 12, 416), new Box(0, 696, 12, 816)});
        assert Arrays.equals(auto, arrange(new Box[3], defaults));
        verify(auto);

        Box left = new Box(0, 40, 6, 104), right = new Box(6, 40, 6, 104);
        Box[] mixed = arrange(new Box[]{null, left, right, left, null}, new int[]{264, 0, 0, 0, 96});
        assert mixed[1].equals(left) && mixed[2].equals(right);
        assert mixed[3].equals(new Box(0, 152, 6, 104));
        assert mixed[0].equals(new Box(0, 264, 12, 264));
        assert mixed[4].equals(new Box(0, 536, 12, 96));
        verify(mixed);

        int big = Integer.MAX_VALUE, small = Integer.MIN_VALUE;
        Box[] extreme = arrange(new Box[]{new Box(small, big, big, big),
                new Box(big, small, small, small), null}, new int[]{0, 0, big});
        verify(extreme);
        assert extreme[0].w == 12 && extreme[0].h == 816;
        assert extreme[1].x == 8 && extreme[1].w == 4 && extreme[1].h == 96;
        assert extreme[2].y + 816 == END;
        Box[] tall = arrange(null, new int[]{816, 816, 816, 816, 816, 816});
        assert height(tall) == 4936;
        verify(tall);
        for (int i = 0; i < 6; i++) {
            Box[] moved = drag(tall, i, new Box(big, big, big, big));
            assert moved[i].equals(new Box(0, END - 816, 12, 816));
            verify(moved);
        }
    }

    private static void gestures() {
        Box a = new Box(0, 0, 6, 264), b = new Box(6, 0, 6, 264);
        Box c = new Box(0, 272, 6, 264);
        Box[] start = {a, b, c};
        assert Arrays.equals(drag(start, 0, b), new Box[]{b, a, c});
        assert Arrays.equals(drag(start, 0, c), new Box[]{c, b, a});
        Box gap = new Box(2, 720, 8, 176);
        assert Arrays.equals(drag(start, 0, gap), new Box[]{gap, b, c});
        assert Arrays.equals(start, drag(start, 0, a));
        Box[] wide = drag(start, 0, new Box(0, 0, 12, 264));
        assert wide[1].equals(new Box(6, 272, 6, 264)) && wide[2].equals(c);
        verify(wide);
        assert Arrays.equals(start, new Box[]{a, b, c});

        // Six valid placements with no remaining contiguous 816dp opening.
        Box[] split = new Box[6];
        split[0] = new Box(0, 0, 12, 96);
        for (int i = 1; i < 6; i++) split[i] = new Box(0, 104 + 1080 * (i - 1), 12, 816);
        Box target = new Box(0, 456, 12, 96);
        Box[] packed = drag(split, 0, target);
        assert packed[0].equals(target);
        verify(packed);
        for (int i = 1; i < 6; i++) assert packed[i].h == 816;
        for (int i = 0; i < 1000; i++) {
            packed = drag(packed, i % 6, new Box(0, END, 12, 816));
            verify(packed);
        }
    }

    private static void format() {
        String canonical = "1:42:0:0:12:264";
        Box b = new Box(0, 0, 12, 264);
        assert canonical.equals(encode(b, 42)) && b.equals(decode(canonical, 42));
        assert encode(null, 42) == null && encode(b, 0) == null && encode(b, -1) == null;
        assert decode("1:0:0:0:12:264", 0) == null;
        for (String bad : new String[]{null, "", canonical + ":", canonical + " ", " " + canonical,
                "1:42:0:0:12", "1:42:0:0:12:264:0", "1:42:0:0:12:0264", "1:42:0:0:12:+264",
                "1:42:-1:0:12:264", "1:42:1:0:12:264", "1:42:0:0:3:264", "1:42:0:0:13:264",
                "1:42:0:-8:12:264", "1:42:0:1:12:264", "1:42:0:0:12:263", "1:42:0:0:12:88",
                "1:42:0:0:12:824", "1:42:0:4944:12:824", "1:42:0:4952:12:816",
                "1:42:0:2147483647:12:264", "1:42:0:2147483648:12:264",
                "1:42:0:00000000000000000000000000000000000000:12:264",
                "1:42:0:0:12:２６４", "2:42:0:0:12:264", "1:042:0:0:12:264", "1:43:0:0:12:264"}) {
            assert decode(bad, 42) == null : bad;
        }
        for (int w = 4; w <= 12; w++) for (int x = 0; x + w <= 12; x++)
            for (int h = 96; h <= 816; h += 8) for (int y : new int[]{0, 8, END - h}) {
                Box candidate = new Box(x, y, w, h);
                assert candidate.equals(decode(encode(candidate, Integer.MAX_VALUE), Integer.MAX_VALUE));
            }
    }

    private static void randomLayouts() {
        Random r = new Random(0xC0FFEE);
        for (int n = 1; n <= 6; n++) for (int trial = 0; trial < 1200; trial++) {
            Box[] requested = new Box[n];
            int[] defaults = new int[n];
            for (int i = 0; i < n; i++) {
                if (r.nextInt(4) != 0) requested[i] = new Box(r.nextInt(13) - 2,
                        r.nextInt(2) == 0 ? r.nextInt(400) : r.nextInt(7000),
                        r.nextInt(14), r.nextInt(1000));
                defaults[i] = r.nextInt(1100);
            }
            Box[] start = arrange(requested, defaults);
            verify(start);
            for (int active = 0; active < n; active++) {
                Box[] original = start.clone();
                int w = 4 + r.nextInt(9), h = 96 + 8 * r.nextInt(91);
                Box goal = new Box(r.nextInt(13 - w), 8 * r.nextInt(1 + (END - h) / 8), w, h);
                Box[] moved = drag(start, active, goal);
                assert Arrays.equals(original, start) && moved[active].equals(goal);
                assert Arrays.equals(moved, drag(start, active, goal)) && moved.length == n;
                assert Arrays.equals(start, drag(start, active, start[active]));
                verify(moved);
                for (int j = 0; j < n; j++) if (j != active) {
                    assert moved[j].w == start[j].w && moved[j].h == start[j].h;
                }
                start = moved;
            }
        }
    }

    public static void main(String[] args) {
        if (!WidgetGridTest.class.desiredAssertionStatus()) throw new AssertionError("Use -ea");
        legacyAndBounds();
        gestures();
        format();
        randomLayouts();
        System.out.println("WidgetGrid OK: " + checked + " layouts and drags, including save/reopen");
    }
}
