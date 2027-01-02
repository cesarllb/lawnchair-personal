package app.lawnchair.personal;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.Executor;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** Split controls live only while the launcher's dialog has focus. */
final class QuickControlPanel {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final View source;
    private final LinearLayout grid;
    private final Context app, context;
    private final FolderTheme theme;
    private final Executor worker;
    private final boolean es;
    private int columns;
    private final Map<QuickControl, Pill> pills = new EnumMap<>(QuickControl.class);
    private final Runnable next = () -> refresh(null, null);
    private final boolean[] requested = new boolean[QuickControl.values().length];
    private final Button wifi, bluetooth;
    private final TextView hint;
    private boolean focused, closed, switching;
    private volatile int generation;
    private Dialog explanation;

    QuickControlPanel(View source, LinearLayout grid, FolderTheme theme, Executor worker,
                      boolean es, float width) {
        this.source = source;
        this.grid = grid;
        this.theme = theme;
        this.worker = worker;
        this.es = es;
        columns = width < 294 ? 1 : 2;
        context = grid.getContext();
        app = context.getApplicationContext();
        hint = theme.text(t("Buscando controles…", "Finding controls…"), 14, theme.quiet, false);
        hint.setPadding(0, theme.dp(4), 0, theme.dp(10));
        grid.addView(hint, MATCH_PARENT, WRAP_CONTENT);
        wifi = permissionButton(QuickControl.WIFI);
        bluetooth = permissionButton(QuickControl.BLUETOOTH);
    }

    private String t(String spanish, String english) { return es ? spanish : english; }

    void focus(boolean active) {
        if (closed || active == focused) return;
        focused = active;
        generation++;
        switching = false;
        main.removeCallbacks(next);
        if (focused) refresh(null, null);
    }

    void close() {
        focus(false);
        closed = true;
        if (explanation != null) explanation.dismiss();
        main.removeCallbacksAndMessages(null);
    }

    private void refresh(QuickControl change, QuickControlState previous) {
        if (!focused || closed || switching) return;
        switching = change != null;
        main.removeCallbacks(next);
        int version = ++generation;
        boolean find = pills.isEmpty();
        worker.execute(() -> {
            if (generation != version) return;
            boolean accepted = previous == null || previous.change(app, change);
            Map<QuickControl, QuickControlState> values = new EnumMap<>(QuickControl.class);
            for (QuickControl control : QuickControl.values()) {
                if (generation != version) return;
                if (!find || control.available(app))
                    values.put(control, QuickControlState.read(app, control, es));
            }
            main.post(() -> {
                if (generation != version || !grid.isAttachedToWindow() || !source.isAttachedToWindow()) return;
                switching = false;
                if (find) build(values);
                boolean direct = false;
                for (Pill pill : pills.values()) {
                    QuickControlState state = values.get(pill.control);
                    pill.update(state);
                    direct |= state.direct;
                }
                if (pills.isEmpty()) return;
                hint.setText(direct ? t("Toca el icono para cambiar o abrir el panel. El nombre abre Ajustes.",
                        "Tap an icon to switch or open a panel. Tap the name for settings.")
                        : t("Toca el icono para abrir el panel de Android o el nombre para ir a Ajustes.",
                        "Tap an icon for the Android panel or its name for settings."));
                permission(wifi, QuickControl.WIFI);
                permission(bluetooth, QuickControl.BLUETOOTH);
                if (!accepted) {
                    toast(t("Cambia este ajuste desde Android.", "Use Android settings to change this."));
                    open(change, false);
                }
                // Refresh after asynchronous radio transitions and while the dialog is visible.
                main.postDelayed(next, change == null ? 2800 : 500);
            });
        });
    }

    private void build(Map<QuickControl, QuickControlState> entries) {
        if (entries.isEmpty()) {
            hint.setText(t("No hay controles disponibles en este dispositivo.",
                    "No controls are available on this device."));
            return;
        }
        for (QuickControl control : entries.keySet()) pills.put(control, new Pill(control));
        rows();
    }

    // Reparent existing cells only when the breakpoint changes. Rebuilding
    // would lose live readings, focus listeners and permission callbacks.
    void width(int pixels) {
        float scale = Math.max(1, context.getResources().getConfiguration().fontScale);
        int count = (pixels / theme.density - 32) / scale < 294 ? 1 : 2;
        if (count == columns) return;
        columns = count;
        if (!pills.isEmpty()) rows();
    }

    private void rows() {
        if (grid.getChildCount() > 1) grid.removeViews(1, grid.getChildCount() - 1);
        LinearLayout row = null;
        int gap = theme.dp(8), index = 0;
        for (Pill pill : pills.values()) {
            if (index % columns == 0) {
                row = new LinearLayout(context);
                row.setBaselineAligned(false);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
                lp.bottomMargin = gap;
                grid.addView(row, lp);
            }
            if (pill.cell.getParent() != null) ((LinearLayout) pill.cell.getParent()).removeView(pill.cell);
            pill.title.setTextSize(columns == 1 ? 15 : 13);
            pill.status.setTextSize(columns == 1 ? 14 : 12);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH_PARENT, 1);
            if (index++ % columns != 0) lp.setMarginStart(gap);
            row.addView(pill.cell, lp);
        }
        grid.addView(wifi, MATCH_PARENT, WRAP_CONTENT);
        grid.addView(bluetooth, MATCH_PARENT, WRAP_CONTENT);
    }

    private void toast(String text) { Toast.makeText(context, text, Toast.LENGTH_SHORT).show(); }

    private void open(QuickControl control, boolean details) {
        if (!(details ? control.details(context) : control.open(context)))
            toast(t("Control no disponible", "Control unavailable"));
    }

    private final class Pill {
        final QuickControl control;
        final LinearLayout cell = new LinearLayout(context);
        final FrameLayout icon = new FrameLayout(context);
        final QuickBar.Glyph glyph = new QuickBar.Glyph(context);
        final LinearLayout details = new LinearLayout(context);
        final TextView title, status;
        final String label;
        QuickControlState reading;

        Pill(QuickControl control) {
            this.control = control;
            label = t(control.es, control.en);
            cell.setGravity(Gravity.CENTER_VERTICAL);
            cell.setMinimumHeight(theme.dp(76));
            cell.setPaddingRelative(theme.dp(5), theme.dp(5), theme.dp(5), theme.dp(5));
            cell.setBaselineAligned(false);
            glyph.mark(control.name());
            icon.addView(glyph, new FrameLayout.LayoutParams(theme.dp(32), theme.dp(32), Gravity.CENTER));
            cell.addView(icon, theme.dp(48), theme.dp(48));
            details.setGravity(Gravity.CENTER_VERTICAL);
            details.setPaddingRelative(theme.dp(4), theme.dp(2), 0, theme.dp(2));
            details.setBackground(theme.touch(Color.TRANSPARENT, 18));
            LinearLayout text = new LinearLayout(context);
            text.setOrientation(LinearLayout.VERTICAL);
            text.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            title = theme.text(label, columns == 1 ? 15 : 13, theme.ink, true);
            // Reserve the full title width. A trailing arrow on the status line
            // lets longer labels and SSIDs wrap without ellipsis on small phones.
            text.addView(title, MATCH_PARENT, WRAP_CONTENT);
            status = theme.text("", columns == 1 ? 14 : 12, theme.quiet, false);
            status.setPadding(0, theme.dp(3), 0, 0);
            Drawable arrow = theme.symbol(FolderTheme.NEXT, theme.quiet, 15);
            arrow.setAutoMirrored(true);
            status.setCompoundDrawablesRelative(null, null, arrow, null);
            text.addView(status, MATCH_PARENT, WRAP_CONTENT);
            details.addView(text, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
            cell.addView(details, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));
            cell.setOnClickListener(v -> open(control, true));
            details.setOnClickListener(v -> open(control, true));
            icon.setOnClickListener(v -> {
                if (reading.direct) refresh(control, reading);
                else if (reading.confirmEnable) {
                    Activity host = activity();
                    if (host == null || !reading.requestEnable(host,
                            intent -> host.startActivityForResult(intent, 0x5b1a))) open(control, true);
                } else open(control, false);
            });
        }

        void update(QuickControlState state) {
            if (reading != null && state.active == reading.active && state.direct == reading.direct
                    && state.permission == reading.permission && state.confirmEnable == reading.confirmEnable
                    && state.text.equals(reading.text)) return;
            reading = state;
            status.setText(state.text);
            status.setTextColor(state.active ? theme.accent : theme.quiet);
            cell.setBackground(theme.touch(state.active ? theme.selected : theme.card, 30));
            icon.setBackground(theme.touch(state.active ? theme.accent : theme.segment, 24));
            glyph.ink.setColor(state.active ? theme.onAccent : theme.accent);
            glyph.invalidate();
            // Expose a single target if Android has no distinct panel or direct action.
            boolean split = state.direct || state.confirmEnable || control.compact();
            target(cell, !split);
            target(icon, split);
            target(details, split);
            String summary = label + ", " + state.text + t(", abrir Ajustes", ", open settings");
            cell.setContentDescription(split ? null : summary);
            details.setContentDescription(split ? summary : null);
            String action;
            if (state.confirmEnable) action = t("Solicitar activar Bluetooth", "Ask to enable Bluetooth");
            else if (!state.direct) action = t("Abrir panel de ", "Open panel for ") + label;
            else if (control == QuickControl.SOUND) action = state.active
                    ? t("Silenciar multimedia", "Mute media") : t("Activar sonido multimedia", "Unmute media");
            else action = (state.active ? t("Desactivar ", "Turn off ") : t("Activar ", "Turn on ")) + label;
            icon.setContentDescription(split ? action : null);
        }

        private void target(View v, boolean accessible) {
            v.setClickable(accessible);
            v.setFocusable(accessible);
            v.setImportantForAccessibility(accessible ? View.IMPORTANT_FOR_ACCESSIBILITY_YES
                    : View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
    }

    private Button permissionButton(QuickControl control) {
        Button b = theme.button(control == QuickControl.WIFI ? t("Ver nombre de Wi-Fi", "Show Wi-Fi name")
                : t("Ver conexión Bluetooth", "Show Bluetooth connection"), () -> explain(control));
        b.setBackground(theme.touch(Color.TRANSPARENT, 24));
        b.setTextColor(theme.accent);
        b.setPadding(theme.dp(8), theme.dp(5), theme.dp(8), theme.dp(5));
        return b;
    }

    private void permission(Button button, QuickControl control) {
        Pill pill = pills.get(control);
        boolean needed = pill != null && pill.reading.permission && activity() != null;
        if (needed && control == QuickControl.BLUETOOTH)
            button.setText(pill.reading.active ? t("Ver conexión Bluetooth", "Show Bluetooth connection")
                    : t("Permitir acceso a Bluetooth", "Allow Bluetooth access"));
        button.setVisibility(needed ? View.VISIBLE : View.GONE);
    }

    private Activity activity() {
        Context c = source.getContext();
        for (int i = 0; i < 12 && c instanceof ContextWrapper; i++) {
            if (c instanceof Activity) {
                Activity a = (Activity) c;
                return a.isFinishing() || a.isDestroyed() ? null : a;
            }
            c = ((ContextWrapper) c).getBaseContext();
        }
        return null;
    }

    private void explain(QuickControl control) {
        Activity host = activity();
        if (host == null || closed) return;
        boolean network = control == QuickControl.WIFI;
        String[] permissions = !network ? new String[]{Manifest.permission.BLUETOOTH_CONNECT}
                : Build.VERSION.SDK_INT <= 28 ? new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}
                : new String[]{Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION};
        boolean settings = requested[control.ordinal()]
                && !host.shouldShowRequestPermissionRationale(permissions[permissions.length-1]);
        String message = network
                ? t("Android exige acceso a la ubicación para mostrar el nombre de la red Wi-Fi conectada. "
                        + "El launcher solo lee el nombre, sin consultar tu posición ni guardar la red.",
                        "Android requires location permission to show the name of the connected Wi-Fi network. "
                        + "The launcher reads only its name, without checking your location or saving the network.")
                : t("El permiso de dispositivos cercanos permite comprobar si hay audio Bluetooth conectado. "
                        + "El launcher no busca dispositivos ni guarda sus nombres.",
                        "Nearby devices permission allows checking for a Bluetooth audio connection. "
                        + "The launcher does not scan for devices or store their names.");
        if (network && Build.VERSION.SDK_INT >= 29)
            message += t(" Android necesita ubicación precisa y la ubicación activada.",
                    " Android requires precise location and Location turned on.");
        if (!network && Build.VERSION.SDK_INT <= 32)
            message += t(" También permite activar y desactivar Bluetooth.",
                    " It also lets you turn Bluetooth on and off.");
        if (!network && Build.VERSION.SDK_INT >= 33)
            message += t(" Con el permiso, toca el icono de Bluetooth para pedir a Android que lo active. "
                            + "Para apagarlo, toca el nombre y usa Ajustes.",
                    " With permission, tap the Bluetooth icon to ask Android to turn it on. "
                            + "To turn it off, tap the name and use settings.");
        message += t(" Puedes cancelar y seguir usando Ajustes.",
                " You can cancel and still use settings.");
        explanation = PersonalPopup.confirm(host, t(control.es, control.en), message,
                settings ? t("Ajustes de la app", "App settings") : t("Continuar", "Continue"), () -> {
                    if (closed || activity() != host) return;
                    try {
                        if (settings) {
                            host.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", host.getPackageName(), null)));
                        } else {
                            requested[control.ordinal()] = true;
                            host.requestPermissions(permissions, network ? 0x5b18 : 0x5b19);
                        }
                    } catch (RuntimeException denied) {
                        toast(t("Permiso no disponible", "Permission unavailable"));
                    }
                });
    }
}
