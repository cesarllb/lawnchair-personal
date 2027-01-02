package app.lawnchair.personal;

import java.util.HashSet;

public final class OrbitWheelTest {
    private static final int RADIUS = 100, SLOP = 8;
    private static int positions;

    public static void main(String[] args) {
        for (int n = 2; n <= 250; n++) {
            browse(n, 1);
            browse(n, -1);
        }
        for (int hz : new int[]{30, 60, 90, 120, 144}) {
            for (int direction : new int[]{1, -1}) {
                // Physics should behave the same across refresh rates.
                OrbitWheel fling = sweep(direction, hz);
                assert fling.release(true) == direction * 5 : "coast " + hz;
                OrbitWheel stop = sweep(direction, hz);
                move(stop, direction * Math.PI / 2, 240);
                assert stop.release(true) == direction * 2;
                assert sweep(direction, hz).release(false) == direction * 2;
            }
        }
        OrbitWheel wheel = new OrbitWheel(13);
        wheel.begin(0, -100, 0);
        wheel.move(1, -107, 60, SLOP, RADIUS);
        assert !wheel.dragged() && wheel.position() == 0;
        wheel.move(1, -115, 100, SLOP, RADIUS);
        assert wheel.dragged() && wheel.release(true) == 0;

        // Passing through the center or sampling a straight chord must never
        // turn a radial swipe into a fling or a shortcut click.
        wheel.setPosition(0);
        wheel.begin(0, -100, 0);
        wheel.move(0, 1, 50, SLOP, RADIUS);
        wheel.move(0, 100, 60, SLOP, RADIUS);
        assert wheel.dragged() && wheel.release(true) == 0;
        wheel.begin(0, -100, 0);
        wheel.move(0, 100, 10, SLOP, RADIUS);
        assert wheel.dragged() && wheel.release(true) == 0;

        // Across the atan2 branch cut, then reverse during the same drag.
        wheel.begin(-100, -1, 0);
        wheel.move(-100, 10, 20, SLOP, RADIUS);
        assert wheel.position() > -.2 && wheel.position() < 0;
        wheel.move(-100, -30, 40, SLOP, RADIUS);
        assert wheel.position() > 0 && wheel.position() < .5;
        assert wheel.dragged();
        assert wheel.release(true) > 0;
        double before = wheel.position();
        wheel.begin(0, -100, 100);
        assert wheel.position() == before && !wheel.dragged();
        assert wheel.release(true) == 0;
        assert wheel.duration(999) <= 780;

        // Only one icon crossfades through the seam, and it is fully
        // transparent at the instant it is rebound. All others keep their app.
        for (int step = -40; step <= 40; step++) {
            int changed = 0;
            for (int i = 0; i < wheel.slots; i++) {
                wheel.setPosition(step + .499);
                int old = wheel.item(i);
                wheel.setPosition(step + .5);
                if (wheel.item(i) != old) {
                    changed++;
                    assert wheel.opacity(i) == 0;
                } else assert wheel.opacity(i) == 1;
            }
            assert changed == 1;
        }
        System.out.println(positions + " wheel positions OK, drag, release, braking, reversal and seam OK");
    }

    private static void browse(int count, int direction) {
        OrbitWheel wheel = new OrbitWheel(count);
        assert wheel.slots == Math.min(count, 7);
        HashSet<Integer> seen = new HashSet<>();
        for (int step = 0; step <= count; step++) {
            int turn = step * direction;
            wheel.setPosition(turn);
            HashSet<Integer> visible = new HashSet<>();
            for (int i = 0; i < wheel.slots; i++) {
                int slot = Math.floorMod(i + turn, wheel.slots);
                int index = wheel.item(i);
                assert index == Math.floorMod(slot - turn, count);
                assert wheel.opacity(i) == 1 && visible.add(index);
                seen.add(index);
            }
            positions++;
        }
        assert seen.size() == count;
    }

    private static OrbitWheel sweep(int direction, int hz) {
        OrbitWheel wheel = new OrbitWheel(23);
        wheel.begin(0, -RADIUS, 0);
        int samples = Math.round(.12f * hz);
        for (int i = 1; i <= samples; i++) {
            move(wheel, direction * Math.PI * i / (2 * samples), Math.round(120.0 * i / samples));
        }
        assert wheel.dragged();
        assert Math.abs(wheel.position() - 1.75 * direction) < .001;
        return wheel;
    }

    private static void move(OrbitWheel wheel, double angle, long time) {
        wheel.move(RADIUS * Math.sin(angle), -RADIUS * Math.cos(angle), time, SLOP, RADIUS);
    }
}
