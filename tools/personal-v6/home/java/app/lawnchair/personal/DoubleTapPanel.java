package app.lawnchair.personal;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import app.lawnchair.hotseat.DockWidgetPickerActivity;
import app.lawnchair.hotseat.DockWidgets;
import app.lawnchair.peek.PeekWidgets;
import com.android.launcher3.Launcher;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** Either the per-app editor or a single live widget. Only the latter subscribes to updates. */
final class DoubleTapPanel extends Dialog implements Application.ActivityLifecycleCallbacks {
    private final Launcher home;
    private final View source;
    private final String key;
    private final FolderTheme theme;
    private final LinearLayout page;
    private final boolean es;
    private boolean picking, hold;
    private final ScrollView scroll;
    private AppWidgetHost host;

    DoubleTapPanel(Launcher home, View source, String key) {
        super(home, FolderTheme.isDark(home) ? android.R.style.Theme_Material_Dialog
                : android.R.style.Theme_Material_Light_Dialog);
        this.home = home;
        this.source = source;
        this.key = key;
        es = NestedFolders.es(home);
        theme = new FolderTheme(getContext());
        setOwnerActivity(home);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setCanceledOnTouchOutside(true);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        getWindow().setDimAmount(.44f);
        scroll = new QuickWidgets.WidgetScroll(getContext());
        scroll.setBackground(theme.box(theme.surface, 28));
        scroll.setClipToOutline(true);
        page = new LinearLayout(getContext());
        page.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(page, MATCH_PARENT, WRAP_CONTENT);
        setContentView(scroll);
    }

    private void open(int maxDp) {
        int width = Math.min(maxDp, Math.max(1, home.getResources().getConfiguration().screenWidthDp - 32));
        getWindow().setLayout(theme.dp(width), WRAP_CONTENT);
        show();
    }

    private void add(View view, int gap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        lp.topMargin = theme.dp(gap);
        page.addView(view, lp);
    }

    void edit() {
        render();
        open(388);
    }

    private void render() {
        page.removeAllViews();
        int pad = theme.dp(20);
        page.setPadding(pad, pad, pad, pad);
        WorkspaceItemInfo item = (WorkspaceItemInfo) source.getTag();
        LinearLayout header = new LinearLayout(getContext());
        header.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(getContext());
        icon.setImageDrawable(item.newIcon(home));
        header.addView(icon, theme.dp(44), theme.dp(44));
        LinearLayout names = new LinearLayout(getContext());
        names.setPaddingRelative(theme.dp(14), 0, 0, 0);
        names.setOrientation(LinearLayout.VERTICAL);
        names.addView(theme.text(es ? "Gestos de la app" : "App gestures", 22, theme.ink, true));
        names.addView(theme.text(String.valueOf(item.title), 14, theme.quiet, false));
        header.addView(names, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        add(header, 0);
        LinearLayout tabs = new LinearLayout(getContext());
        tabs.setBackground(theme.box(theme.segment, 24));
        int inset = theme.dp(4);
        tabs.setPadding(inset, inset, inset, inset);
        tab(tabs, es ? "Doble toque" : "Double tap", false);
        tab(tabs, es ? "Mantener" : "Hold", true);
        add(tabs, 16);
        String slot = slot();
        int action = AppDoubleTap.action(source, slot);
        String hint = hold
                ? (es ? "Mantén pulsado para ver la vista previa. Desliza hasta un acceso y suelta para abrirlo."
                      : "Hold to preview. Slide to a shortcut and release to open it.")
                : (es ? "Un toque abre la app. Dos toques ejecutan la acción elegida."
                      : "Tap to open the app. Double tap to use the selected action.");
        add(theme.text(hint, 14, theme.quiet, false), 14);
        String label = hold ? (es ? "Widget en vivo" : "Live widget") : "Widget";
        if (action > 0) {
            AppWidgetProviderInfo info = DockWidgets.INSTANCE.info(home, slot);
            label += "\n" + (info == null ? (es ? "No disponible" : "Unavailable")
                    : DockWidgets.INSTANCE.labelForProvider(home, info));
        }
        String normal = hold ? (es ? "Menú de accesos" : "Shortcut menu")
                : (es ? "Desactivado" : "Off");
        option(normal, WidgetSymbol.OFF, action == AppDoubleTap.OFF,
                () -> choose(AppDoubleTap.OFF));
        if (hold) {
            option(es ? "Vista rápida de la app" : "App preview",
                    WidgetSymbol.WINDOW, action == AppDoubleTap.FLOATING,
                    () -> choose(AppDoubleTap.FLOATING));
        }
        option(label, WidgetSymbol.EMPTY, action > 0, this::pick);
        if (!hold) option(es ? "Ventana flotante" : "Floating window", WidgetSymbol.WINDOW,
                action == AppDoubleTap.FLOATING, () -> choose(AppDoubleTap.FLOATING));
        if (action > 0) {
            Button change = theme.button(es ? "Cambiar widget" : "Change widget", this::pick);
            change.setTextColor(theme.accent);
            change.setBackground(theme.touch(theme.surface, 24));
            add(change, 4);
        }
        if (hold) {
            add(theme.text(es
                    ? "La vista rápida abre la app en una ventana si Android lo permite. Si no, muestra su widget o una ficha de la app."
                    : "App preview opens a window when Android allows it. Otherwise it shows a widget or an app card.",
                    13, theme.quiet, false), 12);
            add(theme.text(es
                    ? "Suelta sobre el icono para cerrar. Desliza hasta «Más» para abrir el menú completo o empieza hacia un lado para mover el icono."
                    : "Release on the icon to close. Slide to More for the full menu, or start sideways to move the icon.",
                    13, theme.quiet, false), 10);
        } else {
            add(theme.text(es ? "La ventana flotante solo se abre si Android y tu dispositivo lo permiten."
                    : "Floating windows require support from Android and your device.", 13, theme.quiet, false), 12);
        }
        if (item.id >= 0 && (item.container == -100 || item.container == -101)) {
            add(theme.text(es ? "Deslizar hacia arriba" : "Swipe up", 14, theme.quiet, true), 16);
            boolean configured = PeekWidgets.INSTANCE.hasSwipeWidget(source);
            option(configured ? (es ? "Cambiar widget" : "Change widget")
                            : (es ? "Elegir widget" : "Choose widget"),
                    WidgetSymbol.EMPTY, configured, () -> swipe(item));
        }
        Button done = theme.button(es ? "Listo" : "Done", this::dismiss);
        done.setBackground(theme.touch(theme.accent, 24));
        done.setTextColor(theme.onAccent);
        add(done, 16);
    }

    private String slot() { return hold ? HoldPreview.slot(key) : key; }

    private void tab(LinearLayout row, String title, boolean target) {
        Button tab = theme.button(title, () -> {
            if (hold == target) return;
            if (!valid()) { dismiss(); return; }
            hold = target;
            render();
            scroll.scrollTo(0, 0);
        });
        boolean selected = hold == target;
        tab.setSelected(selected);
        tab.setTextSize(15);
        tab.setPadding(theme.dp(4), 0, theme.dp(4), 0);
        tab.setTextColor(selected ? theme.onAccent : theme.ink);
        tab.setBackground(theme.touch(selected ? theme.accent : theme.segment, 22));
        row.addView(tab, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
    }

    private Button option(String label, int kind, boolean selected, Runnable choose) {
        Button row = theme.button(label, choose);
        int ink = selected ? theme.accent : theme.ink;
        row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        row.setTextSize(16);
        row.setTextColor(ink);
        row.setSelected(selected);
        row.setMinHeight(theme.dp(56));
        row.setPaddingRelative(theme.dp(16), theme.dp(10), theme.dp(16), theme.dp(10));
        row.setBackground(theme.touch(selected ? theme.selected : theme.card, 16));
        row.setCompoundDrawablesRelative(new WidgetSymbol(kind, ink, theme.dp(22)), null,
                selected ? new WidgetSymbol(WidgetSymbol.DONE, ink, theme.dp(22)) : null, null);
        row.setCompoundDrawablePadding(theme.dp(12));
        add(row, kind == WidgetSymbol.OFF ? 16 : 6);
        return row;
    }

    private boolean valid() {
        return !home.isFinishing() && !home.isDestroyed() && key.equals(AppDoubleTap.key(source))
                && QuickShortcuts.editable(source, true);
    }

    private void choose(int action) {
        if (!valid()) { dismiss(); return; }
        AppDoubleTap.select(home, slot(), action);
        render();
    }

    private void swipe(WorkspaceItemInfo item) {
        if (!valid() || source.getTag() != item) { dismiss(); return; }
        if (picking) return;
        picking = true;
        try {
            PeekWidgets.configureIcon(home, item);
        } catch (RuntimeException unavailable) {
            failedPicker();
        }
    }

    private void pick() {
        if (!valid()) { dismiss(); return; }
        if (picking) return;
        picking = true;
        try {
            WorkspaceItemInfo item = (WorkspaceItemInfo) source.getTag();
            DockWidgetPickerActivity.Companion.open$lawnchair(home, slot(), item.getTargetComponent().getPackageName());
        } catch (RuntimeException unavailable) {
            failedPicker();
        }
    }

    private void failedPicker() {
        picking = false;
        Toast.makeText(home, es ? "No se pudo abrir el selector." : "Could not open the widget picker.",
                Toast.LENGTH_SHORT).show();
    }

    boolean widget(int id) {
        AppWidgetProviderInfo provider = DockWidgets.INSTANCE.info(home, key);
        if (provider == null) return false;
        AppWidgetHost owner = new AppWidgetHost(home, QuickWidgetGroup.TAP_HOST);
        boolean owned = false;
        for (int candidate : owner.getAppWidgetIds()) if (candidate == id) owned = true;
        if (!owned) return false;
        int pad = theme.dp(10);
        page.setPadding(pad, 0, pad, pad);
        LinearLayout header = new LinearLayout(getContext());
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = theme.text(DockWidgets.INSTANCE.labelForProvider(home, provider).toString(),
                15, theme.ink, true);
        label.setPaddingRelative(pad, 0, pad, 0);
        header.addView(label, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        ImageButton close = new ImageButton(getContext());
        close.setImageDrawable(theme.symbol(FolderTheme.CLOSE, theme.ink, 22));
        close.setContentDescription(es ? "Cerrar widget" : "Close widget");
        close.setBackground(theme.touch(theme.surface, 24));
        close.setOnClickListener(v -> dismiss());
        header.addView(close, theme.dp(48), theme.dp(48));
        add(header, 4);
        AppWidgetHostView view = owner.createView(home, id, provider);
        view.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot) QuickWidgets.updateSize(view, theme);
        });
        page.addView(view, MATCH_PARENT, theme.dp(QuickWidgetGroup.heightDp(provider, theme.density, 0)));
        host = owner;
        try {
            owner.startListening();
            open(560);
            return true;
        } catch (RuntimeException unavailable) {
            stopHost();
            dismiss();
            return false;
        }
    }

    private void stopHost() {
        if (host == null) return;
        try {
            host.stopListening();
        } catch (RuntimeException unavailable) {
            // The profile may already have stopped.
        }
        host = null;
    }

    @Override protected void onStart() {
        super.onStart();
        home.getApplication().registerActivityLifecycleCallbacks(this);
    }
    @Override protected void onStop() {
        home.getApplication().unregisterActivityLifecycleCallbacks(this);
        stopHost();
        super.onStop();
    }
    @Override public void onActivityPaused(Activity a) { if (a == home && !picking) dismiss(); }
    @Override public void onActivityResumed(Activity a) {
        if (a != home || !picking || !isShowing()) return;
        picking = false;
        if (valid()) render();
        else dismiss();
    }
    @Override public void onActivityDestroyed(Activity a) { if (a == home) dismiss(); }
    @Override public void onActivityStarted(Activity a) {}
    @Override public void onActivityStopped(Activity a) {}
    @Override public void onActivityCreated(Activity a, Bundle state) {}
    @Override public void onActivitySaveInstanceState(Activity a, Bundle state) {}
}
