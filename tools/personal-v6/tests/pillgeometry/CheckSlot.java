package app.lawnchair.personal;

import static android.view.View.MeasureSpec.EXACTLY;
import static android.view.View.MeasureSpec.makeMeasureSpec;

import android.graphics.Rect;
import android.view.View;

public class CheckSlot {
    private static final int QSB = 192; // 64dp at 3x

    private static void position(View qsb, int x, int y, int width, boolean inline) {
        PillSlot.measure(qsb, makeMeasureSpec(width, EXACTLY),
                makeMeasureSpec(QSB, EXACTLY), inline);
        assert PillSlot.width(qsb) == width;
        PillSlot.layout(qsb, x, y, x + width, y + QSB);
        assert qsb.width == qsb.measuredWidth && qsb.height == qsb.measuredHeight;
    }

    public static void main(String[] args) {
        SearchPill pill = new SearchPill();
        View host = pill.parent = new View();
        Rect bars = new Rect(0, 84, 0, 72);
        // v6 4x5 profile: 48dp icons, 24dp separation, 48dp bottom margin.
        // DeviceProfile and DockCellSize include labels and pager in the rows.
        for (int rows = 1; rows <= 3; rows++) {
            for (int text : new int[] {0, 48}) {
                int icon = 144, offset = 144;
                int cell = (int) Math.ceil(icon * 2 * 1.125) - icon / 2 + text;
                int gap = 72 + text / 2 + icon - cell + cell / 2 - 16;
                int padding = offset + QSB + gap;
                host.layout(0, 0, 1080, cell * rows + padding);
                host.padding = new Rect(72, 0, 72, padding);
                PillSlot.insets(pill, bars, host.padding, offset, QSB);
                position(pill, 72, host.height - offset - QSB, 936, false);
                assert PillSlot.above(pill);
                assert host.padding.top == QSB + gap && host.padding.bottom == offset;
                assert host.height - host.padding.top - host.padding.bottom == cell * rows;
                assert pill.top == 24 && pill.height == 144;
                assert pill.left == 382 && pill.width == 315;
                assert pill.top + pill.height < host.padding.top;
            }
        }

        // A tight profile has room for a 48dp target and 4dp gap, but not
        // the whole 64dp search row. Reserve the full three-button inset.
        bars.bottom = 144;
        host.layout(0, 0, 1080, 600);
        host.padding = new Rect(72, 0, 72, 300);
        PillSlot.insets(pill, bars, host.padding, 120, QSB);
        position(pill, 72, 288, 936, false);
        assert PillSlot.above(pill) && host.padding.top == 156 && host.padding.bottom == 144;
        assert pill.top == 0 && pill.height == 144;

        // With less space, keep the original icon area and fit the target
        // between the last page indicator and the navigation bar.
        host.padding = new Rect(72, 0, 72, 270);
        PillSlot.insets(pill, bars, host.padding, 120, QSB);
        position(pill, 72, 288, 936, false);
        assert !PillSlot.above(pill) && host.padding.top == 0 && host.padding.bottom == 270;
        assert pill.top == 330 && pill.height == 126;

        // Native top slot remains above the icons without a second swap.
        host.padding = new Rect(72, 216, 72, 144);
        PillSlot.insets(pill, bars, host.padding, -1, QSB);
        position(pill, 72, 0, 936, false);
        assert !PillSlot.above(pill) && host.padding.top == 216 && pill.top == 24;

        // Inline position includes the parent offset. Center the measured
        // button in the slot on either side without taking over the pager.
        host.layout(30, 0, 1830, 384);
        host.padding = new Rect(540, 0, 540, 144);
        PillSlot.insets(pill, bars, host.padding, -1, QSB);
        for (int x : new int[] {30, 1290}) {
            position(pill, x + host.left, 24, 480, true);
            assert pill.left == x + 82 && pill.width == 315 && pill.top == 48;
        }
        View widget = new View();
        position(widget, 45, 30, 990, false);
        assert widget.left == 45 && widget.top == 30 && widget.width == 990;
        assert widget.height == QSB && !PillSlot.above(widget);
        System.out.println("PillSlot geometry OK");
    }
}
