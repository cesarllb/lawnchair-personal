package app.lawnchair.personal;

import android.app.AlarmManager;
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
import android.view.View;
import android.widget.Toast;

import app.lawnchair.hotseat.DockEditor;
import app.lawnchair.hotseat.DockWidgets;
import app.lawnchair.personal.QuickAction.Kind;
import app.lawnchair.qsb.LawnQsbLayout;
import app.lawnchair.qsb.providers.Google;
import com.android.launcher3.Launcher;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import static app.lawnchair.personal.QuickSystem.active;

/** The live dock and the Search preference page share one chooser and one store. */
final class QuickShortcuts {
    private static final Executor APPS = Executors.newSingleThreadExecutor();

    static boolean es(Context context) {
        return "es".equals(context.getResources().getConfiguration().getLocales().get(0).getLanguage());
    }

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("dock_quick_v1", Context.MODE_PRIVATE);
    }

    static int count(Context context) {
        return QuickDraft.visibleCount(prefs(context).getString(QuickDraft.COUNT, null));
    }

    static int logical(Context context, int position) {
        return QuickDraft.logical(prefs(context).getString(QuickDraft.ORDER, null), position);
    }

    static QuickAction read(Context context, int slot) {
        return QuickAction.decode(slot, prefs(context).getString(QuickDraft.key(slot), null));
    }

    static boolean editable(View source, boolean home) {
        if (!source.isAttachedToWindow()) return false;
        if (!home) return true;
        Launcher launcher = Launcher.getLauncher(source.getContext());
        if (launcher != null && DockEditor.INSTANCE.canEdit$lawnchair(launcher)) return true;
        Context c = source.getContext();
        Toast.makeText(c, es(c) ? "Pantalla de inicio bloqueada" : "Home screen locked", Toast.LENGTH_SHORT).show();
        return false;
    }

    // Serialize the compare-and-write so a stale editor cannot overwrite a
    // simultaneous resize or an edit to one of the temporarily hidden slots.
    static synchronized boolean save(View source, boolean home, QuickDraft draft) {
        if (!editable(source, home)) return false;
        Context c = source.getContext();
        SharedPreferences store = prefs(c);
        if (!draft.unchangedSinceOpen(key -> store.getString(key, null))) {
            Toast.makeText(c, es(c) ? "La barra ha cambiado. Abre el editor de nuevo."
                    : "Shortcuts changed. Reopen the editor.", Toast.LENGTH_SHORT).show();
            return false;
        }
        SharedPreferences.Editor edit = store.edit()
                .putString(QuickDraft.COUNT, Integer.toString(draft.count()))
                .putString(QuickDraft.ORDER, draft.order());
        for (int i = 0; i < QuickAction.SLOTS; i++) {
            edit.putString(QuickDraft.key(draft.group(i)), draft.at(i).encode());
        }
        edit.apply();
        return true;
    }

    static String slotTitle(Context c, int slot) {
        return (es(c) ? "Acceso " : "Shortcut ") + (slot + 1);
    }

    static void edit(View source, boolean home, int slot) {
        if (!editable(source, home)) return;
        new QuickEditor(source, home, slot).present();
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

    static void open(View source, int position) {
        Context c = source.getContext();
        if (position < 0 || position >= count(c)) return;
        int slot = logical(c, position);
        QuickAction action = read(c, slot);
        try {
            switch (action.kind) {
                case GOOGLE: google(c); return;
                case ADD: edit(source, true, position); return;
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
                case WIDGETS: QuickWidgets.show(c, position); return;
                case APPS: LawnQsbLayout.activateQuick(c); return;
                case CAMERA: case CLOCK: case CALENDAR: case SETTINGS: case VOICE:
                    if (!QuickIntents.open(c, action.kind)) unavailable(c);
                    return;
            }
        } catch (RuntimeException missing) {
            unavailable(c);
        }
    }

    // The public API exposes one upcoming alarm for this user. Never cache its time or
    // run the publisher's PendingIntent. Opening the clock is a separate user action.
    static void nextAlarm(View target, java.util.function.Consumer<String> show) {
        Context c = target.getContext().getApplicationContext();
        APPS.execute(() -> {
            String text = null;
            try {
                AlarmManager manager = c.getSystemService(AlarmManager.class);
                AlarmManager.AlarmClockInfo info = manager == null ? null : manager.getNextAlarmClock();
                if (info != null && info.getTriggerTime() > System.currentTimeMillis()) {
                    java.util.Date when = new java.util.Date(info.getTriggerTime());
                    java.util.Locale locale = c.getResources().getConfiguration().getLocales().get(0);
                    text = new java.text.SimpleDateFormat("EEE", locale).format(when)
                            + ", " + android.text.format.DateFormat.getTimeFormat(c).format(when);
                }
            } catch (RuntimeException restricted) {
                // A missing preview never blocks the shortcut.
            }
            String result = text;
            target.post(() -> show.accept(result));
        });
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
}
