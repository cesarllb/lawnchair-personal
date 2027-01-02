package app.lawnchair.personal;

import android.app.Dialog;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import app.lawnchair.personal.QuickAction.Icon;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** A small chooser owned by the source view, in either the editor or the launcher. */
final class QuickPanels extends Dialog implements View.OnAttachStateChangeListener {
    private final View source;
    private final FolderTheme theme;
    private final boolean es;
    private final LinearLayout grid;
    private final int width;
    private LinearLayout row;

    private QuickPanels(View source, String title) {
        super(source.getContext(), FolderTheme.isDark(source.getContext())
                ? android.R.style.Theme_Material_Dialog : android.R.style.Theme_Material_Light_Dialog);
        this.source = source;
        Context c = getContext();
        theme = new FolderTheme(c);
        es = QuickShortcuts.es(c);
        Configuration config = c.getResources().getConfiguration();
        width = Math.min(416, config.screenWidthDp - 24);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setTitle(title);
        setCanceledOnTouchOutside(true);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        getWindow().setDimAmount(.46f);
        ScrollView scroll = new ScrollView(c);
        if (Build.VERSION.SDK_INT >= 29) scroll.setForceDarkAllowed(false);
        scroll.setBackground(theme.box(theme.surface, 28));
        scroll.setClipToOutline(true);
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = theme.dp(16);
        box.setPadding(p, theme.dp(10), p, p);
        LinearLayout header = new LinearLayout(c);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView text = theme.text(title, 20, theme.ink, true);
        if (Build.VERSION.SDK_INT >= 28) text.setAccessibilityHeading(true);
        header.addView(text, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        ImageButton close = new ImageButton(c);
        close.setBackgroundTintList(null);
        close.setImageTintList(null);
        close.setImageDrawable(theme.symbol(FolderTheme.CLOSE, theme.ink, 22));
        close.setBackground(theme.touch(theme.surface, 24));
        close.setContentDescription(es ? "Cerrar" : "Close");
        close.setOnClickListener(v -> dismiss());
        header.addView(close, theme.dp(48), theme.dp(48));
        box.addView(header);
        grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.VERTICAL);
        box.addView(grid, MATCH_PARENT, WRAP_CONTENT);
        scroll.addView(box, MATCH_PARENT, WRAP_CONTENT);
        setContentView(scroll);
    }

    @Override protected void onStart() {
        super.onStart();
        source.addOnAttachStateChangeListener(this);
        getWindow().setLayout(theme.dp(width), WRAP_CONTENT);
    }

    @Override protected void onStop() {
        source.removeOnAttachStateChangeListener(this);
        super.onStop();
    }

    @Override public void onViewAttachedToWindow(View v) {}
    @Override public void onViewDetachedFromWindow(View v) { dismiss(); }

    static void icons(View source, Icon active, Consumer<Icon> choose) {
        if (!source.isAttachedToWindow()) return;
        QuickPanels panel = new QuickPanels(source,
                QuickShortcuts.es(source.getContext()) ? "Icono del acceso" : "Shortcut icon");
        panel.catalog(active, choose);
        panel.show();
    }

    private void catalog(Icon active, Consumer<Icon> choose) {
        boolean automatic = active == Icon.AUTO;
        Button auto = theme.button(Icon.AUTO.label(es), () -> { choose.accept(Icon.AUTO); dismiss(); });
        auto.setSelected(automatic);
        auto.setBackground(theme.touch(automatic ? theme.selected : theme.card, 24));
        auto.setTextColor(automatic ? theme.accent : theme.ink);
        if (automatic) auto.setCompoundDrawablesRelative(theme.symbol(FolderTheme.CHECK, theme.accent, 18),
                null, null, null);
        grid.addView(auto, MATCH_PARENT, WRAP_CONTENT);
        int columns = effectiveWidth() < 288 ? 2 : 4;
        int index = 0;
        for (Icon icon : Icon.values()) {
            if (icon == Icon.AUTO) continue;
            tile(index++, columns, icon.name(), icon.label(es), icon == active,
                    () -> { choose.accept(icon); dismiss(); });
        }
    }

    static void controls(View source, Executor worker) {
        if (!source.isAttachedToWindow()) return;
        QuickPanels panel = new QuickPanels(source,
                QuickAction.Kind.CONTROLS.label(QuickShortcuts.es(source.getContext())));
        panel.grid.addView(panel.theme.text(panel.es ? "Buscando controles…" : "Finding controls…",
                14, panel.theme.quiet, false));
        panel.show();
        Context app = source.getContext().getApplicationContext();
        worker.execute(() -> {
            List<QuickControl> choices = new ArrayList<>();
            for (QuickControl control : QuickControl.values()) {
                if (control.available(app)) choices.add(control);
            }
            source.post(() -> {
                if (panel.isShowing() && source.isAttachedToWindow()) panel.fill(choices);
            });
        });
    }

    private void fill(List<QuickControl> choices) {
        grid.removeAllViews();
        if (choices.isEmpty()) {
            grid.addView(theme.text(es ? "No hay controles disponibles en este dispositivo."
                    : "No controls are available on this device.", 15, theme.quiet, false));
            return;
        }
        int columns = effectiveWidth() < 268 ? 1 : 2;
        int index = 0;
        for (QuickControl control : choices) {
            tile(index++, columns, control.name(), es ? control.es : control.en, false, () -> {
                if (control.open(getContext())) dismiss();
                else Toast.makeText(getContext(), es ? "Control no disponible" : "Control unavailable",
                        Toast.LENGTH_SHORT).show();
            });
        }
    }

    private float effectiveWidth() {
        return (width - 32) / Math.max(1, getContext().getResources().getConfiguration().fontScale);
    }

    private void tile(int index, int columns, String mark, String label, boolean selected, Runnable click) {
        Context c = getContext();
        int gap = theme.dp(6);
        if (index % columns == 0) {
            row = new LinearLayout(c);
            row.setBaselineAligned(false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            lp.topMargin = gap;
            grid.addView(row, lp);
        }
        LinearLayout cell = new LinearLayout(c);
        cell.setGravity(Gravity.CENTER);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setMinimumHeight(theme.dp(columns == 4 ? 72 : 80));
        cell.setPadding(theme.dp(3), gap, theme.dp(3), gap);
        cell.setFocusable(true);
        cell.setContentDescription(label);
        cell.setSelected(selected);
        cell.setBackground(theme.touch(selected ? theme.accent : theme.card, selected ? 26 : 18));
        cell.setOnClickListener(v -> click.run());
        QuickBar.Glyph glyph = new QuickBar.Glyph(c);
        glyph.mark(mark);
        glyph.ink.setColor(selected ? theme.onAccent : theme.accent);
        cell.addView(glyph, theme.dp(32), theme.dp(32));
        TextView text = theme.text(label, columns == 4 ? 12 : 14, selected ? theme.onAccent : theme.ink, true);
        text.setGravity(Gravity.CENTER);
        text.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        cell.addView(text, MATCH_PARENT, WRAP_CONTENT);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH_PARENT, 1);
        if (index % columns != 0) lp.setMarginStart(gap);
        row.addView(cell, lp);
    }
}
