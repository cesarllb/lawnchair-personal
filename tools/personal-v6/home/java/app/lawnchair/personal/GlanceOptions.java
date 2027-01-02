package app.lawnchair.personal;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import app.lawnchair.studio.StudioRuntime;
import kotlin.jvm.functions.Function1;

/** Inline controls under the existing At a Glance preview. */
public final class GlanceOptions extends LinearLayout {
    public static final Function1<Context, View> FACTORY = GlanceOptions::new;

    private final boolean es;
    private final int ink, muted, accent, onAccent, surface, track;
    private final TextView full, half, explanation;

    private GlanceOptions(Context context) {
        super(context);
        Configuration config = getResources().getConfiguration();
        es = "es".equals(config.getLocales().get(0).getLanguage());
        boolean dark = (config.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        ink = dark ? 0xfff4f1fc : 0xff1c1a25;
        muted = dark ? 0xffcbc6d6 : 0xff494655;
        accent = dark ? 0xffc3c8ff : 0xff48559d;
        onAccent = dark ? 0xff1c245b : 0xffffffff;
        surface = dark ? 0xff24232e : 0xfff1eff9;
        track = dark ? 0xff383743 : 0xffe1dfec;

        setLayoutParams(new ViewGroup.LayoutParams(-1, -2));
        setOrientation(VERTICAL);
        int pad = dp(16);
        setPadding(0, dp(10), 0, dp(4));
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(VERTICAL);
        card.setBackground(shape(surface, 24));
        card.setPadding(pad, dp(10), pad, dp(14));
        addView(card, new LayoutParams(-1, -2));

        Switch toggle = new Switch(context);
        toggle.setText(es ? "Fondo transparente" : "Transparent background");
        toggle.setTextColor(ink);
        toggle.setTextSize(16);
        toggle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        toggle.setSwitchPadding(dp(12));
        toggle.setMinHeight(dp(48));
        toggle.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        toggle.setTrackTintList(colors(accent, dark ? 0xff777582 : 0xff83818e));
        toggle.setThumbTintList(colors(onAccent, surface));
        toggle.setChecked(GlanceLayout.transparent(this));
        card.addView(toggle, new LayoutParams(-1, -2));
        explanation = text(14, muted);
        explanation.setPadding(0, 0, 0, pad);
        card.addView(explanation, new LayoutParams(-1, -2));
        describe(toggle.isChecked());
        toggle.setOnCheckedChangeListener((button, checked) -> {
            GlanceLayout.preferences(context).edit().putBoolean(GlanceLayout.TRANSPARENT, checked).apply();
            describe(checked);
            StudioRuntime.INSTANCE.changed$lawnchair();
        });

        TextView title = text(15, ink);
        title.setText(es ? "Ancho en el escritorio" : "Home screen width");
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setPadding(0, 0, 0, dp(10));
        card.addView(title, new LayoutParams(-1, -2));

        LinearLayout row = new LinearLayout(context);
        row.setBackground(shape(track, 22));
        int gap = dp(4);
        row.setPadding(gap, gap, gap, gap);
        card.addView(row, new LayoutParams(-1, -2));
        full = choice(row, es ? "Completo" : "Full width", false);
        half = choice(row, es ? "Mitad" : "Half width", true);
        select(GlanceLayout.half(context));
    }

    private void describe(boolean enabled) {
        explanation.setText(enabled
                ? (es ? "Los patrones se ven detrás de la fecha y el tiempo." : "Patterns show behind the date and weather.")
                : (es ? "Los patrones dejan libre el área del widget." : "Patterns stay clear of the widget."));
    }

    private TextView choice(LinearLayout row, String title, boolean compact) {
        TextView button = text(14, ink);
        button.setText(title);
        button.setMinHeight(dp(48));
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(5), dp(6), dp(5), dp(6));
        button.setOnClickListener(v -> {
            if (v.isSelected()) return;
            if (!GlanceLayout.setHalf(getContext(), compact)) {
                Toast.makeText(getContext(), es ? "Primero, mueve los elementos que hay junto al widget."
                        : "Move the items beside the widget first.", Toast.LENGTH_LONG).show();
                return;
            }
            select(compact);
            StudioRuntime.INSTANCE.changed$lawnchair();
        });
        row.addView(button, new LayoutParams(0, -2, 1f));
        return button;
    }

    private void select(boolean compact) {
        for (TextView button : new TextView[]{full, half}) {
            boolean active = (button == half) == compact;
            button.setSelected(active);
            button.setBackground(active ? shape(accent, 18) : null);
            button.setTypeface(Typeface.DEFAULT, active ? Typeface.BOLD : Typeface.NORMAL);
            button.setTextColor(active ? onAccent : ink);
        }
    }

    private TextView text(float size, int color) {
        TextView label = new TextView(getContext());
        label.setTextSize(size);
        label.setTextColor(color);
        return label;
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private static ColorStateList colors(int enabled, int disabled) {
        return new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{enabled, disabled});
    }
}
