package app.lawnchair.personal;

import android.app.Dialog;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.AsyncTask;
import android.os.Build;
import android.os.Process;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.FutureTask;
import java.util.function.Consumer;

/** Searchable app groups for devices where the launcher sheet cannot start. */
final class StackPicker extends BaseAdapter {
    private final PersonalPopup.Search box;
    private final StackChoices<AppWidgetProviderInfo> choices;
    private List<StackChoices.Row<AppWidgetProviderInfo>> rows;

    static Dialog show(StackEditor editor, Consumer<AppWidgetProviderInfo> select) {
        PersonalPopup.Search box = PersonalPopup.search(editor, editor.text("Añadir widget", "Add widget"),
                editor.text("Buscar app o widget", "Search apps or widgets"),
                editor.text("Cargando widgets…", "Loading widgets…"));
        box.setOnCancelListener(dialog -> select.accept(null));
        Context app = editor.getApplicationContext();
        FutureTask<Void> task = new FutureTask<>(() -> {
            StackChoices<AppWidgetProviderInfo> choices = load(app);
            editor.runOnUiThread(() -> {
                if (!box.isShowing() || editor.isFinishing() || editor.isDestroyed()) return;
                box.status.setText(editor.text("No hay widgets disponibles", "No widgets available"));
                if (choices == null) return;
                new StackPicker(box, choices, select);
                box.status.setText(editor.text("No hay coincidencias", "No matches"));
            });
            return null;
        });
        box.setOnDismissListener(dialog -> task.cancel(true));
        try { AsyncTask.THREAD_POOL_EXECUTOR.execute(task); }
        catch (RuntimeException busy) { box.dismiss(); throw busy; }
        return box;
    }

    private static StackChoices<AppWidgetProviderInfo> load(Context app) {
        List<StackChoices.Row<AppWidgetProviderInfo>> rows = new ArrayList<>();
        Map<String, String> apps = new HashMap<>();
        try {
            PackageManager pm = app.getPackageManager();
            float density = app.getResources().getDisplayMetrics().density;
            for (AppWidgetProviderInfo info : AppWidgetManager.getInstance(app).getInstalledProviders()) {
                if (Thread.currentThread().isInterrupted()) return null;
                if (info == null || info.provider == null || !Process.myUserHandle().equals(info.getProfile())
                        || (info.widgetCategory & AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) == 0
                        || (Build.VERSION.SDK_INT >= 28
                        && (info.widgetFeatures & AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER) != 0))
                    continue;
                String pkg = info.provider.getPackageName();
                String name = apps.get(pkg);
                if (name == null) {
                    try { name = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString(); }
                    catch (PackageManager.NameNotFoundException | RuntimeException gone) { name = pkg; }
                    apps.put(pkg, name);
                }
                String title;
                try { title = info.loadLabel(pm).toString(); }
                catch (RuntimeException missing) { title = name; }
                String size = Build.VERSION.SDK_INT >= 31 && info.targetCellWidth > 0 && info.targetCellHeight > 0
                        ? info.targetCellWidth + " × " + info.targetCellHeight
                        : Math.round(info.minWidth / density) + " × " + Math.round(info.minHeight / density) + " dp";
                rows.add(new StackChoices.Row<>(pkg, name, title + "  ·  " + size, info));
            }
        } catch (RuntimeException unavailable) { return null; }
        return rows.isEmpty() ? null : new StackChoices<>(rows);
    }

    private StackPicker(PersonalPopup.Search box, StackChoices<AppWidgetProviderInfo> choices,
            Consumer<AppWidgetProviderInfo> select) {
        this.box = box;
        this.choices = choices;
        rows = choices.rows("");
        box.list.setAdapter(this);
        box.list.setOnItemClickListener((parent, view, index, id) -> {
            StackChoices.Row<AppWidgetProviderInfo> row = getItem(index);
            if (row.widget == null) {
                choices.toggle(row.pkg);
                rows = choices.rows("");
                notifyDataSetChanged();
            } else {
                box.dismiss();
                select.accept(row.widget);
            }
        });
        box.search.setEnabled(true);
        box.search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            public void onTextChanged(CharSequence text, int start, int before, int count) {}
            public void afterTextChanged(Editable text) {
                rows = choices.rows(text.toString());
                notifyDataSetChanged();
                box.list.setSelection(0);
            }
        });
    }

    @Override public int getCount() { return rows.size(); }
    @Override public StackChoices.Row<AppWidgetProviderInfo> getItem(int i) { return rows.get(i); }
    @Override public long getItemId(int i) { return i; }
    @Override public boolean areAllItemsEnabled() { return false; }
    @Override public boolean isEnabled(int i) {
        return getItem(i).widget != null || box.search.getText().toString().trim().isEmpty();
    }
    @Override public int getViewTypeCount() { return 2; }
    @Override public int getItemViewType(int i) { return getItem(i).widget == null ? 0 : 1; }
    @Override public View getView(int i, View recycled, ViewGroup parent) {
        TextView row = (TextView) recycled;
        if (row == null) {
            FolderTheme theme = box.theme;
            boolean header = getItemViewType(i) == 0;
            row = theme.text("", 16, header ? theme.accent : theme.ink, header);
            row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            row.setPaddingRelative(theme.dp(header ? 12 : 32), theme.dp(9), theme.dp(12), theme.dp(9));
            row.setMinHeight(theme.dp(50));
        }
        row.setText(getItem(i).label);
        return row;
    }
}
