package app.lawnchair.personal;

import android.app.AlertDialog;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.LauncherUserInfo;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;
import android.provider.AlarmClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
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

/** The live dock and the Search preference page share one chooser and one store. */
final class QuickShortcuts {
    private static final Executor APPS = Executors.newSingleThreadExecutor();
    private static final Kind[] OPTIONS = {Kind.APP, Kind.WIDGETS, Kind.APPS, Kind.CAMERA,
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
            if (option == Kind.APP) labels[i] = spanish ? "Elegir aplicación…" : "Choose app…";
            else if (option == Kind.WIDGETS) labels[i] = spanish ? "Configurar widgets…" : "Set up widgets…";
            else if (option == Kind.ADD) labels[i] = spanish ? "Dejar vacío" : "Leave empty";
            else labels[i] = option.label(spanish);
        }
        new AlertDialog.Builder(c).setTitle(slotTitle(c, slot))
                .setSingleChoiceItems(labels, checked, (dialog, i) -> {
                    dialog.dismiss();
                    if (OPTIONS[i] == Kind.APP) pick(source, home, slot);
                    else save(source, home, slot, QuickAction.of(OPTIONS[i]));
                })
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private static void unavailable(Context c) {
        Toast.makeText(c, es(c) ? "Acceso no disponible" : "Shortcut unavailable", Toast.LENGTH_SHORT).show();
    }

    static void google(Context c) {
        try {
            c.startActivity(Google.INSTANCE.createSearchIntent());
        } catch (RuntimeException missingApp) {
            try {
                c.startActivity(Google.INSTANCE.createWebsiteIntent());
            } catch (RuntimeException missingBrowser) {
                unavailable(c);
            }
        }
    }

    static void open(View source, int slot) {
        Context c = source.getContext();
        QuickAction action = read(c, slot);
        Intent intent;
        try {
            switch (action.kind) {
                case ADD: edit(source, true, slot); return;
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
                case CAMERA: intent = new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA); break;
                case VOICE: intent = new Intent(RecognizerIntent.ACTION_WEB_SEARCH); break;
                case CLOCK: intent = new Intent(AlarmClock.ACTION_SHOW_ALARMS); break;
                case CALENDAR:
                    intent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR);
                    break;
                case SETTINGS: intent = new Intent(Settings.ACTION_SETTINGS); break;
                default: return;
            }
            c.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException unavailable) {
            unavailable(c);
        }
    }

    // Never copy private-space entries onto the regular home screen, even when unlocked.
    private static boolean active(Context context, LauncherApps apps, UserHandle user) {
        if (user == null) return false;
        if (Process.myUserHandle().equals(user)) return true;
        UserManager users = context.getSystemService(UserManager.class);
        return users.isUserUnlocked(user) && !users.isQuietModeEnabled(user)
                && (Build.VERSION.SDK_INT < 35 || Api35.visible(apps, user));
    }

    private static final class Api35 {
        static boolean visible(LauncherApps apps, UserHandle user) {
            LauncherUserInfo info = apps.getLauncherUserInfo(user);
            return info != null && !UserManager.USER_TYPE_PROFILE_PRIVATE.equals(info.getUserType());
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
        Collator order = Collator.getInstance();
        available.sort((a, b) -> order.compare(a.label, b.label));
        return available;
    }

    private static void pick(View source, boolean home, int slot) {
        if (!editable(source, home)) return;
        Context c = source.getContext();
        boolean spanish = es(c);
        LinearLayout content = new LinearLayout(c);
        content.setOrientation(LinearLayout.VERTICAL);
        int inset = Math.round(c.getResources().getDisplayMetrics().density * 16);
        content.setPadding(inset, 0, inset, 0);
        EditText search = new EditText(c);
        search.setSingleLine();
        search.setHint(spanish ? "Buscar aplicación" : "Find app");
        search.setEnabled(false);
        content.addView(search);
        ListView list = new ListView(c);
        content.addView(list, -1, Math.round(c.getResources().getDisplayMetrics().density * 320));
        TextView status = new TextView(c);
        status.setText(spanish ? "Cargando…" : "Loading…");
        content.addView(status);
        list.setEmptyView(status);
        AlertDialog dialog = new AlertDialog.Builder(c).setTitle(slotTitle(c, slot)).setView(content)
                .setNegativeButton(android.R.string.cancel, null).show();
        APPS.execute(() -> {
            List<Entry> entries = new ArrayList<>();
            try {
                entries.addAll(listApps(c.getApplicationContext()));
            } catch (RuntimeException unavailable) {
                // Empty state below.
            }
            list.post(() -> {
                if (!dialog.isShowing() || !source.isAttachedToWindow()) return;
                status.setText(spanish ? "Sin aplicaciones disponibles" : "No apps available");
                ArrayAdapter<Entry> adapter = new ArrayAdapter<>(c, android.R.layout.simple_list_item_1,
                        new ArrayList<>(entries));
                list.setAdapter(adapter);
                list.setOnItemClickListener((parent, view, index, id) -> {
                    Entry app = adapter.getItem(index);
                    dialog.dismiss();
                    save(source, home, slot, app.action);
                });
                search.setEnabled(true);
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
