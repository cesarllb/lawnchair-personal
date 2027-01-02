package app.lawnchair.personal;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.os.UserManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.EditorInfo;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** A single dialog session. No cross-profile icon or shortcut-name cache survives dismissal. */
final class QuickPicker implements View.OnAttachStateChangeListener {
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern SPACE = Pattern.compile("[\\s\\p{Z}]+");
    private final View source;
    private final Consumer<QuickAction> choose;
    private final String saved;
    private final boolean system, es;
    private final Context app;
    private final PersonalPopup.Search dialog;
    private final FolderTheme theme;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newFixedThreadPool(2);
    private final Rows adapter = new Rows();
    private final LruCache<Entry, Drawable> icons = new LruCache<>(24);
    private final HashMap<Entry, IconJob> loading = new HashMap<>();
    private final Runnable refresh = this::visibleIcons;
    private final BroadcastReceiver locked = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent event) { dialog.dismiss(); }
    };
    private boolean watching, closed, checking, scheduled;

    static void show(View source, QuickAction selected, boolean system, Consumer<QuickAction> choose) {
        if (!source.isAttachedToWindow()) return;
        new QuickPicker(source, selected, system, choose);
    }

    private QuickPicker(View source, QuickAction selected, boolean system, Consumer<QuickAction> choose) {
        this.source = source;
        this.choose = choose;
        this.system = system;
        saved = selected == null ? null : selected.encode();
        Context c = source.getContext();
        app = c.getApplicationContext();
        es = QuickShortcuts.es(c);
        dialog = PersonalPopup.search(c, system ? text("Accesos del sistema", "System shortcuts")
                        : text("Aplicaciones", "Apps"),
                system ? text("Buscar app o acceso", "Find app or shortcut") : text("Buscar aplicación", "Find app"),
                text("Cargando…", "Loading…"));
        theme = dialog.theme;
        source.addOnAttachStateChangeListener(this);
        dialog.setOnDismissListener(d -> close());
        IntentFilter changes = new IntentFilter(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE);
        changes.addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED);
        try {
            if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(locked, changes, Context.RECEIVER_NOT_EXPORTED);
            else app.registerReceiver(locked, changes);
            watching = true;
        } catch (SecurityException unavailable) {
            // Profiles are also checked before loading an icon and committing a choice.
        }
        worker.execute(this::load);
    }

    private String text(String spanish, String english) { return es ? spanish : english; }

    private boolean showing() {
        return !closed && dialog.isShowing() && source.isAttachedToWindow();
    }

    @Override public void onViewAttachedToWindow(View v) {}
    @Override public void onViewDetachedFromWindow(View v) {
        close();
        dialog.dismiss();
    }

    private void close() {
        if (closed) return;
        closed = true;
        source.removeOnAttachStateChangeListener(this);
        if (watching) app.unregisterReceiver(locked);
        worker.shutdownNow();
        main.removeCallbacksAndMessages(null);
        dialog.list.removeCallbacks(refresh);
        loading.clear();
        icons.evictAll();
        adapter.items.clear();
        dialog.list.setAdapter(null);
    }

    private static String fold(String value) {
        String normalized = Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return MARKS.matcher(normalized).replaceAll("");
    }

    private static final class Entry {
        final QuickAction action;
        final String key, label, publisher, keywords;
        boolean missingIcon;
        final LauncherActivityInfo activity;
        final ShortcutInfo shortcut;
        final UserHandle user;

        Entry(QuickAction action, String label, String publisher, LauncherActivityInfo activity, ShortcutInfo shortcut) {
            this.action = action;
            key = action.encode();
            this.label = label;
            this.publisher = publisher;
            this.activity = activity;
            this.shortcut = shortcut;
            user = shortcut == null ? activity.getUser() : shortcut.getUserHandle();
            String pkg = shortcut == null ? activity.getComponentName().getPackageName() : action.packageName;
            keywords = fold(label + " " + publisher + " " + pkg);
        }

        boolean matches(String[] terms) {
            for (String term : terms) if (!keywords.contains(term)) return false;
            return true;
        }
    }

    private void listApps(List<Entry> entries) {
        LauncherApps apps = app.getSystemService(LauncherApps.class);
        UserManager users = app.getSystemService(UserManager.class);
        Set<String> seen = new HashSet<>();
        for (UserHandle user : apps.getProfiles()) {
            try {
                if (!QuickSystem.active(app, apps, user)) continue;
                long serial = users.getSerialNumberForUser(user);
                if (serial < 0) continue;
                for (LauncherActivityInfo activity : apps.getActivityList(null, user)) {
                    if (Thread.currentThread().isInterrupted()) return;
                    if (!user.equals(activity.getUser())) continue;
                    QuickAction action = QuickAction.app(serial, activity.getComponentName().flattenToString());
                    if (!seen.add(action.encode())) continue;
                    String name = app.getPackageManager().getUserBadgedLabel(activity.getLabel(), user).toString();
                    entries.add(new Entry(action, name, "", activity, null));
                }
            } catch (RuntimeException unavailable) {
                // Other profiles may still be usable.
            }
        }
    }

    private void load() {
        List<Entry> entries = new ArrayList<>();
        try {
            if (system) {
                if (!QuickSystem.list(app, (action, publisher, name, activity, shortcut) ->
                        entries.add(new Entry(action, name, publisher, activity, shortcut)))) {
                    main.post(this::homeSettings);
                    return;
                }
            } else listApps(entries);
            Collator order = Collator.getInstance();
            entries.sort((a, b) -> {
                int group = order.compare(a.publisher, b.publisher);
                return group != 0 ? group : order.compare(a.label, b.label);
            });
        } catch (RuntimeException unavailable) {
            entries.clear();
        }
        main.post(() -> display(entries));
    }

    private void homeSettings() {
        if (!showing()) return;
        dialog.search.setVisibility(View.GONE);
        dialog.status.setText(text("Elige Lawnchair como app de inicio para ver los accesos.\nAbrir ajustes",
                "Set Lawnchair as your home app to see shortcuts.\nOpen settings"));
        dialog.status.setFocusable(true);
        dialog.status.setTextColor(theme.accent);
        dialog.status.setOnClickListener(v -> {
            try {
                app.startActivity(new Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                dialog.dismiss();
            } catch (RuntimeException missing) {
                Toast.makeText(app, text("No se pueden abrir los ajustes de inicio",
                        "Unable to open home settings"), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void display(List<Entry> entries) {
        if (!showing()) return;
        if (entries.isEmpty()) {
            dialog.search.setVisibility(View.GONE);
            dialog.status.setText(system ? text("Las apps de los perfiles activos no ofrecen accesos.",
                    "No apps in your active profiles offer shortcuts.")
                    : text("No hay aplicaciones disponibles en los perfiles activos.",
                            "No apps are available in your active profiles."));
            return;
        }
        dialog.status.setText(text("Sin resultados. Toca para borrar la búsqueda.",
                "No matches. Tap to clear the search."));
        dialog.status.setTextColor(theme.accent);
        dialog.status.setFocusable(true);
        dialog.status.setOnClickListener(v -> dialog.search.setText(""));
        adapter.items.addAll(entries);
        dialog.list.setAdapter(adapter);
        dialog.list.setOnItemClickListener((parent, view, index, id) -> commit(adapter.getItem(index)));
        dialog.list.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override public void onScrollStateChanged(AbsListView list, int state) {}
            @Override public void onScroll(AbsListView list, int first, int count, int total) { schedule(); }
        });
        dialog.list.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> schedule());
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).key.equals(saved)) {
                dialog.list.setSelection(i);
                break;
            }
        }
        dialog.search.setEnabled(true);
        dialog.search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence t, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence t, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable input) {
                String[] terms = SPACE.split(fold(input.toString()).trim());
                adapter.items.clear();
                for (Entry entry : entries) if (entry.matches(terms)) adapter.items.add(entry);
                adapter.notifyDataSetChanged();
                dialog.list.setSelection(0);
                schedule();
            }
        });
        dialog.search.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH || adapter.getCount() != 1) return false;
            commit(adapter.getItem(0));
            return true;
        });
    }

    private boolean available(Entry entry, LauncherApps apps) {
        return QuickSystem.active(app, apps, entry.user)
                && (!system || apps.hasShortcutHostPermission())
                && app.getSystemService(UserManager.class).getSerialNumberForUser(entry.user) == entry.action.serial;
    }

    private void commit(Entry entry) {
        if (!showing() || checking) return;
        checking = true;
        worker.execute(() -> {
            try {
                if (available(entry, app.getSystemService(LauncherApps.class))) {
                    main.post(() -> {
                        if (!showing()) return;
                        dialog.dismiss();
                        if (source.isAttachedToWindow()) choose.accept(entry.action);
                    });
                    return;
                }
            } catch (RuntimeException unavailable) {
                // The profile or shortcut host may have changed since the list opened.
            }
            main.post(() -> {
                if (!showing()) return;
                dialog.dismiss();
                Toast.makeText(app, text("Este acceso ya no está disponible",
                        "This shortcut is no longer available"), Toast.LENGTH_SHORT).show();
            });
        });
    }

    // ListView asks for offscreen rows while measuring. Only its actual children
    // after layout are allowed to trigger work, one job per entry at most.
    private void schedule() {
        if (closed || scheduled) return;
        scheduled = true;
        dialog.list.postOnAnimation(refresh);
    }

    private void visibleIcons() {
        scheduled = false;
        if (!showing()) return;
        Set<Entry> visible = new HashSet<>();
        if (dialog.list.isShown()) {
            for (int i = 0; i < dialog.list.getChildCount(); i++) {
                Row row = (Row) dialog.list.getChildAt(i);
                if (row.getBottom() <= 0 || row.getTop() >= dialog.list.getHeight()) continue;
                Entry entry = row.bound;
                visible.add(entry);
                if (!entry.missingIcon && icons.get(entry) == null && !loading.containsKey(entry)) {
                    IconJob task = new IconJob(entry);
                    loading.put(entry, task);
                    worker.execute(task);
                }
            }
        }
        for (IconJob task : loading.values()) task.visible = visible.contains(task.entry);
    }

    private final class IconJob implements Runnable {
        final Entry entry;
        volatile boolean visible = true;
        IconJob(Entry entry) { this.entry = entry; }

        @Override public void run() {
            boolean requested = visible;
            Drawable icon = null;
            if (requested) {
                try {
                    LauncherApps apps = app.getSystemService(LauncherApps.class);
                    if (available(entry, apps)) {
                        icon = system ? QuickSystem.icon(app, apps, entry.shortcut, entry.activity)
                                : entry.activity.getBadgedIcon(0);
                    }
                } catch (RuntimeException unavailable) {
                    // Do not resolve a similarly named app in a different profile.
                }
            }
            Drawable result = icon;
            main.post(() -> {
                loading.remove(entry);
                if (!showing()) return;
                if (!requested) {
                    if (visible) schedule();
                    return;
                }
                // A removed icon must not trigger a new binder query on every scroll.
                entry.missingIcon = result == null;
                if (result == null) return;
                icons.put(entry, result);
                for (int i = 0; i < dialog.list.getChildCount(); i++) {
                    Row row = (Row) dialog.list.getChildAt(i);
                    if (row.bound == entry) row.icon.setImageDrawable(result);
                }
            });
        }
    }

    private final class Rows extends BaseAdapter {
        final ArrayList<Entry> items = new ArrayList<>();
        @Override public int getCount() { return items.size(); }
        @Override public Entry getItem(int position) { return items.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View recycled, ViewGroup parent) {
            Row row = recycled == null ? new Row() : (Row) recycled;
            row.bind(getItem(position));
            return row;
        }
    }

    private final class Row extends LinearLayout {
        final ImageView icon;
        final TextView title, detail;
        final View mark;
        Entry bound;
        boolean checked;

        Row() {
            super(dialog.getContext());
            setGravity(Gravity.CENTER_VERTICAL);
            setMinimumHeight(theme.dp(system ? 66 : 58));
            setPaddingRelative(theme.dp(12), theme.dp(8), theme.dp(12), theme.dp(8));
            icon = new ImageView(getContext());
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(icon, theme.dp(36), theme.dp(36));
            LinearLayout labels = new LinearLayout(getContext());
            labels.setOrientation(VERTICAL);
            labels.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            labels.setPaddingRelative(theme.dp(12), 0, theme.dp(8), 0);
            title = theme.text("", 16, theme.ink, false);
            title.setMaxLines(2);
            title.setEllipsize(TextUtils.TruncateAt.END);
            labels.addView(title);
            detail = theme.text("", 13, theme.quiet, false);
            detail.setSingleLine(true);
            detail.setEllipsize(TextUtils.TruncateAt.END);
            detail.setPadding(0, theme.dp(3), 0, 0);
            if (system) labels.addView(detail);
            addView(labels, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
            mark = new View(getContext()) {
                final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override protected void onDraw(Canvas c) {
                    int save = c.save();
                    c.scale(theme.density, theme.density);
                    paint.setColor(checked ? theme.accent : theme.quiet);
                    paint.setStyle(checked ? Paint.Style.FILL : Paint.Style.STROKE);
                    paint.setStrokeCap(Paint.Cap.ROUND);
                    paint.setStrokeWidth(2);
                    c.drawCircle(12, 12, 9, paint);
                    if (checked) {
                        paint.setColor(theme.onAccent);
                        c.drawLine(8, 12, 11, 15, paint);
                        c.drawLine(11, 15, 16, 9, paint);
                    }
                    c.restoreToCount(save);
                }
            };
            addView(mark, theme.dp(24), theme.dp(24));
        }

        void bind(Entry entry) {
            boolean active = entry.key.equals(saved);
            if (bound == null || active != checked) {
                checked = active;
                setBackground(theme.touch(checked ? theme.selected : Color.TRANSPARENT, 16));
                title.setTypeface(checked ? theme.medium : android.graphics.Typeface.DEFAULT);
                mark.invalidate();
            }
            bound = entry;
            title.setText(entry.label);
            if (system) detail.setText(entry.publisher);
            setContentDescription(system ? entry.label + ", " + entry.publisher : entry.label);
            icon.setImageDrawable(icons.get(entry));
        }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName(RadioButton.class.getName());
            info.setCheckable(true);
            info.setChecked(checked);
        }
    }
}
