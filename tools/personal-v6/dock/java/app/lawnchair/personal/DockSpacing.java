package app.lawnchair.personal;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.function.IntConsumer;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** Bounded editor. The preview and sliders only touch the draft, even on Back,
 * outside taps, window rotation, or detachment of the underlying Compose node. */
final class DockSpacing extends Dialog {
    private final FolderTheme t;
    private final DockLayout original, draft;
    private final LinearLayout fields;
    private final DockGallery.Sketch sketch;
    private final Button floating, panel;
    private final boolean es;

    DockSpacing(FolderTheme source, DockLayout.Settings settings, boolean es, int slots, int columns, int rows) {
        super(source.context, FolderTheme.isDark(source.context) ? android.R.style.Theme_Material_Dialog
                : android.R.style.Theme_Material_Light_Dialog);
        this.es = es;
        t = new FolderTheme(getContext());
        original = settings.read();
        draft = settings.read();
        String title = es ? "Forma y espacio" : "Shape and spacing";
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setTitle(title);
        setCanceledOnTouchOutside(true);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        getWindow().setDimAmount(.42f);
        LinearLayout body = column();
        if (Build.VERSION.SDK_INT >= 29) body.setForceDarkAllowed(false);
        body.setBackground(t.box(t.surface, 28));
        body.setPadding(t.dp(16), t.dp(12), t.dp(16), t.dp(12));
        TextView header = t.text(title, 20, t.ink, true);
        if (Build.VERSION.SDK_INT >= 28) header.setAccessibilityHeading(true);
        header.setPadding(t.dp(4), t.dp(4), t.dp(4), t.dp(10));
        ScrollView scroll = new ScrollView(getContext());
        fields = column();
        scroll.addView(fields, MATCH_PARENT, WRAP_CONTENT);
        // Let the sample scroll in short landscape and large-text windows.
        boolean shortWindow = height() < 480 || t.context.getResources().getConfiguration().fontScale > 1.4f;
        LinearLayout head = shortWindow ? fields : body;
        head.addView(header, MATCH_PARENT, WRAP_CONTENT);
        sketch = new DockGallery.Sketch(t, draft, true);
        sketch.content(slots, columns, rows);
        sketch.setBackground(t.box(t.card, 20));
        head.addView(sketch, MATCH_PARENT, t.dp(shortWindow ? 82 : 110));
        body.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));

        floating = t.button(es ? "Flotante" : "Floating", () -> select(true));
        panel = t.button("Panel", () -> select(false));
        select(draft.floating);
        fields.addView(pair(floating, panel), MATCH_PARENT, WRAP_CONTENT);
        if (!settings.enabled.getState().getValue()) {
            TextView info = t.text(es ? "Cambiar la forma o los márgenes activa el fondo del dock."
                    : "Changing the shape or margins turns on the dock background.", 13, t.quiet, false);
            info.setPadding(t.dp(4), t.dp(8), t.dp(4), 0);
            fields.addView(info, MATCH_PARENT, WRAP_CONTENT);
        }
        slider(es ? "Radio de las esquinas" : "Corner radius",
                Math.round(draft.radius), 100, " dp", i -> draft.radius = i);
        section(es ? "Márgenes del fondo" : "Background margins");
        slider(es ? "Izquierdo" : "Left", draft.left, 100, " px", i -> draft.left = i);
        slider(es ? "Derecho" : "Right", draft.right, 100, " px", i -> draft.right = i);
        slider(es ? "Superior" : "Top", draft.top, 100, " px", i -> draft.top = i);
        slider(es ? "Inferior" : "Bottom", draft.bottom, 100, " px", i -> draft.bottom = i);
        section(es ? "Posición" : "Position");
        slider(es ? "Espacio bajo el dock" : "Space below dock",
                Math.round(10 * draft.space), 17, "%", i -> draft.space = i / 10f);
        slider(es ? "Altura del indicador de páginas" : "Page indicator height",
                Math.round(10 * draft.indicator), 10, "%", i -> draft.indicator = i / 10f);

        Button cancel = t.button(es ? "Cancelar" : "Cancel", this::cancel);
        cancel.setTextColor(t.ink);
        cancel.setBackground(t.touch(Color.TRANSPARENT, 26));
        Button save = t.button(es ? "Guardar" : "Save", () -> {
            if (!isShowing()) return;
            dismiss();
            settings.save(original, draft);
        });
        save.setTextColor(t.onAccent);
        save.setBackground(t.touch(t.accent, 26));
        body.addView(pair(cancel, save), MATCH_PARENT, WRAP_CONTENT);
        setContentView(body, new LinearLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
    }

    private int height() {
        return Math.min(656, t.context.getResources().getConfiguration().screenHeightDp - 40);
    }

    void present() {
        show();
        int width = t.context.getResources().getConfiguration().screenWidthDp;
        getWindow().setLayout(t.dp(Math.min(450, width - 32)), t.dp(height()));
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(getContext());
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private LinearLayout pair(Button a, Button b) {
        LinearLayout row = new LinearLayout(getContext());
        row.setPadding(0, t.dp(10), 0, 0);
        row.setBaselineAligned(false);
        for (Button button : new Button[]{a, b}) {
            button.setPadding(t.dp(6), t.dp(6), t.dp(6), t.dp(6));
            LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
            if (button == b) cell.setMarginStart(t.dp(8));
            row.addView(button, cell);
        }
        return row;
    }

    private void select(boolean value) {
        draft.floating = value;
        for (Button b : new Button[]{floating, panel}) {
            boolean active = (b == floating) == value;
            b.setSelected(active);
            b.setBackground(t.touch(active ? t.selected : t.card, 24));
            b.setTextColor(active ? t.accent : t.ink);
            b.setCompoundDrawablePadding(t.dp(3));
            b.setCompoundDrawablesRelative(active ? t.symbol(FolderTheme.CHECK, t.accent, 16) : null,
                    null, null, null);
        }
        sketch.invalidate();
    }

    private void section(String title) {
        TextView text = t.text(title, 14, t.accent, true);
        if (Build.VERSION.SDK_INT >= 28) text.setAccessibilityHeading(true);
        text.setPadding(t.dp(4), t.dp(12), 0, 0);
        fields.addView(text, MATCH_PARENT, WRAP_CONTENT);
    }

    private void slider(String label, int current, int max, String unit, IntConsumer set) {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(t.dp(4), t.dp(10), t.dp(4), 0);
        TextView title = t.text(label, 15, t.ink, false);
        row.addView(title, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        TextView value = t.text("", 14, t.accent, true);
        value.setPaddingRelative(t.dp(6), 0, 0, 0);
        value.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(value, WRAP_CONTENT, WRAP_CONTENT);
        fields.addView(row, MATCH_PARENT, WRAP_CONTENT);
        SeekBar bar = new SeekBar(getContext());
        bar.setMax(max);
        bar.setProgress(current);
        bar.setKeyProgressIncrement(1);
        bar.setThumbTintList(ColorStateList.valueOf(t.accent));
        bar.setProgressTintList(ColorStateList.valueOf(t.accent));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(t.line));
        bar.setId(View.generateViewId());
        title.setLabelFor(bar.getId());
        IntConsumer format = i -> {
            String text = (unit.equals("%") ? 10 * i : i) + unit;
            value.setText(text);
            if (Build.VERSION.SDK_INT >= 30) bar.setStateDescription(text);
            else bar.setContentDescription(label + ", " + text);
        };
        format.accept(bar.getProgress());
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int progress, boolean user) {
                if (!user) return;
                set.accept(progress);
                format.accept(progress);
                sketch.invalidate();
            }
            @Override public void onStartTrackingTouch(SeekBar b) {}
            @Override public void onStopTrackingTouch(SeekBar b) {}
        });
        fields.addView(bar, MATCH_PARENT, t.dp(48));
    }
}
