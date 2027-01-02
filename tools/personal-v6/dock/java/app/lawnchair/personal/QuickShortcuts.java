package app.lawnchair.personal;

import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.drawable.Drawable;
import android.os.UserHandle;
import android.os.UserManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Toast;

import app.lawnchair.hotseat.DockEditor;
import app.lawnchair.hotseat.DockWidgets;
import app.lawnchair.personal.QuickAction.Kind;
import app.lawnchair.qsb.LawnQsbLayout;
import app.lawnchair.qsb.providers.Google;
import com.android.launcher3.Launcher;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import static app.lawnchair.personal.QuickSystem.active;

/** The live dock and the Search preference page share one chooser and one store. */
final class QuickShortcuts {
    private static final Executor APPS = Executors.newSingleThreadExecutor();
    private static final Kind[] OPTIONS = {Kind.SHORTCUT, Kind.APP, Kind.WIDGETS, Kind.APPS, Kind.CAMERA,
            Kind.VOICE, Kind.CLOCK, Kind.CALENDAR, Kind.SETTINGS, Kind.ADD};

    static boolean es(Context context) {
        return "es".equals(context.getResources().getConfiguration().getLocales().get(0).getLanguage());
    }

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("dock_quick_v1", Context.MODE_PRIVATE);
    }

    static QuickAction read(Context context, int slot) {
        return QuickAction.decode(slot, prefs(context).getString("slot_" + slot, null));
    }

    private static boolean editable(View source, boolean home) {
        if (!source.isAttachedToWindow()) return false;
        if (!home) return true;
        Launcher launcher = Launcher.getLauncher(source.getContext());
        if (launcher != null && DockEditor.INSTANCE.canEdit$lawnchair(launcher)) return true;
        Context c = source.getContext();
        Toast.makeText(c, es(c) ? "Pantalla de inicio bloqueada" : "Home screen locked", Toast.LENGTH_SHORT).show();
        return false;
    }

    private static void save(View source, boolean home, int slot, QuickAction action) {
        if (!editable(source, home)) return;
        Context context = source.getContext();
        prefs(context).edit().putString("slot_" + slot, action.encode()).apply();
        if (action.kind == Kind.WIDGETS) QuickWidgets.edit(context, slot);
    }

    static String slotTitle(Context c, int slot) {
        return (es(c) ? "Acceso " : "Shortcut ") + (slot + 1);
    }

    static void edit(View source, boolean home, int slot) {
        if (!editable(source, home)) return;
        Context c = source.getContext();
        boolean spanish = es(c);
        Kind selected = read(c, slot).kind;
        String[] labels = new String[OPTIONS.length];
        int checked = -1;
        for (int i = 0; i < OPTIONS.length; i++) {
            Kind option = OPTIONS[i];
            if (option == selected) checked = i;
            if (option == Kind.SHORTCUT) labels[i] = spanish ? "Accesos del sistema…" : "System shortcuts…";
            else if (option == Kind.APP) labels[i] = spanish ? "Elegir aplicación…" : "Choose app…";
            else if (option == Kind.WIDGETS) labels[i] = spanish ? "Configurar widgets…" : "Set up widgets…";
            else if (option == Kind.ADD) labels[i] = spanish ? "Dejar vacío" : "Leave empty";
            else labels[i] = option.label(spanish);
        }
        PersonalPopup.choose(c, slotTitle(c, slot), labels, checked, i -> {
            Kind option = OPTIONS[i];
            if (option == Kind.APP || option == Kind.SHORTCUT) pick(source, home, slot, option == Kind.SHORTCUT);
            else save(source, home, slot, QuickAction.of(option));
        });
    }

    private static void unavailable(Context c) {
        Toast.makeText(c, es(c) ? "Acceso no disponible" : "Shortcut unavailable", Toast.LENGTH_SHORT).show();
    }

    static void google(Context c) {
        try {
            c.startActivity(Google.INSTANCE.createSearchIntent().setFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException missingApp) {
            try {
                c.startActivity(Google.INSTANCE.createWebsiteIntent().setFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (RuntimeException missingBrowser) {
                unavailable(c);
            }
        }
    }

    static void open(View source, int slot) {
        Context c = source.getContext();
        QuickAction action = read(c, slot);
        try {
            switch (action.kind) {
                case ADD: edit(source, true, slot); return;
                case SHORTCUT:
                    if (!QuickSystem.launch(c, action)) unavailable(c);
                    return;
                case APP:
                    LauncherApps apps = c.getSystemService(LauncherApps.class);
                    UserHandle user = c.getSystemService(UserManager.class).getUserForSerialNumber(action.serial);
                    ComponentName component = ComponentName.unflattenFromString(action.component);
                    if (component == null || !active(c, apps, user)) {
                        unavailable(c);
                        return;
                    }
                    apps.startMainActivity(component, user, null, null);
                    return;
                case WIDGETS: QuickWidgets.show(c, slot); return;
                case APPS: LawnQsbLayout.activateQuick(c); return;
                case CAMERA: case CLOCK: case CALENDAR: case SETTINGS: case VOICE:
                    if (!QuickIntents.open(c, action.kind)) unavailable(c);
                    return;
            }
        } catch (RuntimeException missing) {
            unavailable(c);
        }
    }

    interface AppReceiver {
        void loaded(CharSequence label, Drawable icon);
    }

    // A group takes its identity from its first widget. Read provider metadata
    // off the UI thread without constructing widgets or starting a host.
    static void resolveGroup(View target, int slot, AppReceiver receiver) {
        Context c = target.getContext().getApplicationContext();
        APPS.execute(() -> {
            try {
                DockWidgets widgets = DockWidgets.INSTANCE;
                QuickWidgetGroup group = new QuickWidgetGroup(widgets.prefs(c), slot);
                List<Integer> order = group.items();
                if (order.isEmpty()) return;
                AppWidgetProviderInfo first = widgets.info(c, group.key(order.get(0)));
                if (first == null || !active(c, c.getSystemService(LauncherApps.class), first.getProfile())) return;
                CharSequence name = widgets.labelForProvider(c, first);
                Drawable icon = first.loadIcon(c, 0);
                if (name != null && icon != null) target.post(() -> receiver.loaded(name, icon));
            } catch (RuntimeException removedOrLocked) {
                // Keep the group glyph when the provider is unavailable.
            }
        });
    }

    static void resolve(View target, QuickAction action, AppReceiver receiver) {
        Context c = target.getContext().getApplicationContext();
        APPS.execute(() -> {
            try {
                if (action.kind == Kind.SHORTCUT) {
                    QuickSystem.resolve(c, action, (name, icon) -> target.post(() -> receiver.loaded(name, icon)));
                    return;
                }
                LauncherApps apps = c.getSystemService(LauncherApps.class);
                UserHandle user = c.getSystemService(UserManager.class).getUserForSerialNumber(action.serial);
                ComponentName component = ComponentName.unflattenFromString(action.component);
                if (component == null || !active(c, apps, user)) return;
                for (LauncherActivityInfo app : apps.getActivityList(component.getPackageName(), user)) {
                    if (component.equals(app.getComponentName())) {
                        CharSequence name = c.getPackageManager().getUserBadgedLabel(app.getLabel(), user);
                        Drawable icon = app.getBadgedIcon(0);
                        target.post(() -> receiver.loaded(name, icon));
                        return;
                    }
                }
            } catch (RuntimeException removedOrLocked) {
                // Leave the editable fallback icon. Never resolve another user's package instead.
            }
        });
    }

    private static final class Entry {
        final QuickAction action;
        final String label;
        Entry(QuickAction action, String label) {
            this.action = action;
            this.label = label;
        }
        @Override public String toString() { return label; }
    }

    private static List<Entry> listApps(Context c) {
        ArrayList<Entry> available = new ArrayList<>();
        LauncherApps apps = c.getSystemService(LauncherApps.class);
        UserManager users = c.getSystemService(UserManager.class);
        for (UserHandle user : apps.getProfiles()) {
            try {
                if (!active(c, apps, user)) continue;
                long serial = users.getSerialNumberForUser(user);
                if (serial < 0) continue;
                for (LauncherActivityInfo app : apps.getActivityList(null, user)) {
                    String id = app.getComponentName().flattenToString();
                    String label = c.getPackageManager().getUserBadgedLabel(app.getLabel(), user).toString();
                    available.add(new Entry(QuickAction.app(serial, id), label));
                }
            } catch (RuntimeException unavailableProfile) {
                // Work profile may be locked while we're collecting entries.
            }
        }
        return available;
    }

    private static void pick(View source, boolean home, int slot, boolean system) {
        if (!editable(source, home)) return;
        Context c = source.getContext();
        boolean spanish = es(c);
        String hint = system ? (spanish ? "Buscar app o acceso" : "Find app or shortcut")
                : (spanish ? "Buscar aplicación" : "Find app");
        String title = system ? (spanish ? "Accesos del sistema" : "System shortcuts") : slotTitle(c, slot);
        PersonalPopup.Search dialog = PersonalPopup.search(c, title, hint, spanish ? "Cargando…" : "Loading…");
        ListView list = dialog.list;
        EditText search = dialog.search;
        Context app = c.getApplicationContext();
        APPS.execute(() -> {
            List<Entry> entries = new ArrayList<>();
            boolean allowed = true;
            try {
                if (system) allowed = QuickSystem.list(app, (action, name) -> entries.add(new Entry(action, name)));
                else entries.addAll(listApps(app));
                Collator order = Collator.getInstance();
                entries.sort((a, b) -> order.compare(a.label, b.label));
            } catch (RuntimeException unavailable) {
                // Some devices disable LauncherApps for secondary users.
            }
            boolean showHomeSettings = !allowed;
            source.post(() -> {
                if (!dialog.isShowing() || !source.isAttachedToWindow()) return;
                if (showHomeSettings) {
                    search.setVisibility(View.GONE);
                    dialog.status.setText(spanish
                            ? "Elige Lawnchair como inicio predeterminado para leer los accesos. Toca aquí para abrir Ajustes."
                            : "Make Lawnchair your default home app to read shortcuts. Tap here to open Settings.");
                    dialog.status.setFocusable(true);
                    dialog.status.setOnClickListener(v -> {
                        try {
                            c.startActivity(new Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                            dialog.dismiss();
                        } catch (RuntimeException missing) {
                            unavailable(c);
                        }
                    });
                    return;
                }
                dialog.status.setText(system ? (spanish ? "Sin accesos disponibles" : "No shortcuts available")
                        : (spanish ? "Sin aplicaciones disponibles" : "No apps available"));
                String saved = read(c, slot).encode();
                ArrayAdapter<Entry> adapter = dialog.adapter(new ArrayList<>(entries),
                        item -> saved.equals(item.action.encode()));
                list.setAdapter(adapter);
                list.setOnItemClickListener((parent, view, index, id) -> {
                    Entry entry = adapter.getItem(index);
                    dialog.dismiss();
                    save(source, home, slot, entry.action);
                });
                search.setEnabled(!entries.isEmpty());
                search.addTextChangedListener(new TextWatcher() {
                    @Override public void beforeTextChanged(CharSequence t, int start, int count, int after) {}
                    @Override public void onTextChanged(CharSequence t, int start, int before, int count) {}
                    @Override public void afterTextChanged(Editable text) {
                        String query = text.toString().trim().toLowerCase(Locale.getDefault());
                        adapter.setNotifyOnChange(false);
                        adapter.clear();
                        for (Entry entry : entries) {
                            if (entry.label.toLowerCase(Locale.getDefault()).contains(query)) adapter.add(entry);
                        }
                        adapter.notifyDataSetChanged();
                    }
                });
            });
        });
    }
}
