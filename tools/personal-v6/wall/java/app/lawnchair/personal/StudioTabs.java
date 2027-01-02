package app.lawnchair.personal;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.compose.runtime.MutableIntState;
import kotlin.Unit;
import kotlin.jvm.functions.Function1;

/** One full-width control. The selected segment follows the original Studio tab state. */
public final class StudioTabs extends LinearLayout {
    private final FolderTheme theme;
    private final Paint marker = new Paint(Paint.ANTI_ALIAS_FLAG);
    private MutableIntState state;
    private int selected = -1;
    private ValueAnimator animator;

    public static Function1<Context, View> factory() { return StudioTabs::new; }
    public static Function1<View, Unit> bind(MutableIntState state, int index) {
        return v -> {
            ((StudioTabs) v).select(state, index);
            return Unit.INSTANCE;
        };
    }

    private StudioTabs(Context c) {
        super(c);
        theme = new FolderTheme(c);
        marker.setColor(theme.accent);
        setWillNotDraw(false);
        setBackground(theme.box(theme.segment, 20));
        if (Build.VERSION.SDK_INT >= 29) setForceDarkAllowed(false);
        String[] titles = QuickShortcuts.es(c)
                ? new String[]{"Estilos", "Ajustar", "Biblioteca"}
                : new String[]{"Styles", "Adjust", "Library"};
        for (int i = 0; i < titles.length; i++) {
            int index = i;
            TextView button = theme.text(titles[i], 14, theme.ink, true);
            button.setGravity(Gravity.CENTER);
            button.setMinimumHeight(theme.dp(48));
            button.setPadding(theme.dp(2), theme.dp(6), theme.dp(2), theme.dp(6));
            button.setMaxLines(2);
            button.setEllipsize(TextUtils.TruncateAt.END);
            button.setFocusable(true);
            button.setBackground(theme.touch(0, 20));
            button.setOnClickListener(v -> {
                if (state != null && selected != index) state.setIntValue(index);
            });
            addView(button, new LayoutParams(0, LayoutParams.MATCH_PARENT, i == 2 ? 1.22f : 1f));
        }
    }

    private void select(MutableIntState next, int index) {
        state = next;
        if (index == selected || index < 0 || index >= getChildCount()) return;
        boolean animate = selected >= 0 && isLaidOut() && ValueAnimator.areAnimatorsEnabled();
        selected = index;
        for (int i = 0; i < getChildCount(); i++) {
            TextView item = (TextView) getChildAt(i);
            item.setSelected(i == index);
            item.setTextColor(i == index ? theme.onAccent : theme.ink);
        }
        if (animator != null) animator.cancel();
        if (!animate) {
            invalidate();
            return;
        }
        // Fade the new selection in place. Avoid moving a high-contrast label
        // onto a low-contrast track while switching tabs.
        animator = ValueAnimator.ofFloat(.94f, 1f);
        animator.setDuration(155);
        animator.addUpdateListener(a -> {
            marker.setAlpha(Math.round(255 * (float) a.getAnimatedValue()));
            invalidate();
        });
        animator.start();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (selected < 0) return;
        View item = getChildAt(selected);
        float radius = theme.dp(19);
        canvas.drawRoundRect(item.getLeft(), 0, item.getRight(), getHeight(), radius, radius, marker);
    }

    @Override protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        marker.setAlpha(255);
        super.onDetachedFromWindow();
    }
}
