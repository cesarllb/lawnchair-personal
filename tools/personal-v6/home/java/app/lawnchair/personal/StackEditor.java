package app.lawnchair.personal;

import static android.appwidget.AppWidgetManager.*;
import static android.appwidget.AppWidgetProviderInfo.*;

import android.app.Activity;
import android.app.Dialog;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.UserHandle;
import android.util.Log;
import android.util.SizeF;
import android.view.Window;
import android.widget.Toast;
import app.lawnchair.stack.WidgetStacks;
import java.util.ArrayList;
import java.util.List;

/** Uses the desktop pager's own host and storage. The base is never an extra page. */
public class StackEditor extends Activity {
    private static final String TAG = "WidgetStacks";
    private static final String COMPONENT = "android.intent.extra.COMPONENT_NAME";
    private static final String USER = "android.intent.extra.USER";
    private static final int EDIT = 607;
    private final WidgetStacks stacks = WidgetStacks.INSTANCE;
    private final StackFlow flow = new StackFlow();
    private final Handler main = new Handler(Looper.getMainLooper());
    private AppWidgetManager manager;
    private WidgetStacks.StackHost host;
    private StackPanel panel;
    private Dialog localPicker;
    private int base, removed, removedAt;
    private boolean restoreSelection;
    private final Runnable expire = () -> { releaseRemoved(); panel.hideUndo(); };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        base = getIntent().getIntExtra("stack_base", 0);
        manager = AppWidgetManager.getInstance(this);
        host = stacks.host$lawnchair(this);
        if (state != null) {
            flow.id = state.getInt("id");
            flow.stage = state.getInt("stage");
            removed = state.getInt("removed");
            removedAt = state.getInt("index");
            restoreSelection = state.getBoolean("restore");
        }
        if (base <= 0 || info(base) == null) {
            Toast.makeText(this, text("Widget original no disponible", "Original widget unavailable"),
                    Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        panel = new StackPanel(this);
        // Discard an allocation restored from the retired flat picker.
        if (flow.stage == 601) discard();
        refresh();
        if (removed > 0) offerUndo();
        if (flow.stage == StackFlow.LOCAL) main.post(this::chooseLocal);
        if (flow.stage == StackFlow.CHECK_BOUND || flow.stage == StackFlow.CHECK_CONFIGURED)
            main.post(() -> verify(0));
    }

    String text(String es, String en) {
        return getResources().getConfiguration().getLocales().get(0).getLanguage().equals("es") ? es : en;
    }

    AppWidgetProviderInfo info(int id) {
        try { return manager.getAppWidgetInfo(id); }
        catch (RuntimeException e) { Log.w(TAG, "Widget provider unavailable", e); return null; }
    }

    private List<Integer> members() {
        return new ArrayList<>(stacks.members$lawnchair(this, base));
    }

    private int selected() { return stacks.selected$lawnchair(this, base); }

    private void refresh() {
        List<Integer> pages = members();
        int active = selected();
        pages.add(0, base);
        panel.show(pages, pages.contains(active) ? active : base, flow.id > 0);
    }

    @Override protected void onResume() {
        super.onResume();
        if (panel != null && flow.id == 0) refresh();
    }

    private Bundle sizeOptions() {
        float density = getResources().getDisplayMetrics().density;
        int w = Math.max(1, Math.round(getIntent().getIntExtra("stack_width", 1) / density));
        int h = Math.max(1, Math.round(getIntent().getIntExtra("stack_height", 1) / density));
        Bundle options = new Bundle();
        options.putInt(OPTION_APPWIDGET_HOST_CATEGORY, WIDGET_CATEGORY_HOME_SCREEN);
        options.putInt(OPTION_APPWIDGET_MIN_WIDTH, w);
        options.putInt(OPTION_APPWIDGET_MAX_WIDTH, w);
        options.putInt(OPTION_APPWIDGET_MIN_HEIGHT, h);
        options.putInt(OPTION_APPWIDGET_MAX_HEIGHT, h);
        if (Build.VERSION.SDK_INT >= 31) {
            ArrayList<SizeF> sizes = new ArrayList<>();
            sizes.add(new SizeF(w, h));
            options.putParcelableArrayList(OPTION_APPWIDGET_SIZES, sizes);
        }
        return options;
    }

    void add(boolean retryHome) {
        if (flow.id != 0 || members().size() >= StackFlow.LIMIT - 1) return;
        releaseRemoved();
        panel.hideUndo();
        try {
            List<Integer> current = members();
            flow.start(host.allocateAppWidgetId(), base, current);
            panel.busy();
            // Quickstep hosts the same searchable, per-app sheet as the desktop.
            // It returns a provider and profile. Only this host may bind its ID.
            Intent launcher = new Intent(Intent.ACTION_PICK)
                    .setClassName(this, "com.android.launcher3.QuickstepWidgetPickerActivity")
                    .putExtra("stack_picker", true)
                    .putExtra("picker_title", text("Añadir widget", "Add widget"))
                    .putExtra("picker_description", text("Toca un widget para añadirlo a la pila",
                            "Tap a widget to add it to the stack"))
                    .putExtra("categoryFilter", WIDGET_CATEGORY_HOME_SCREEN);
            try { startActivityForResult(launcher, StackFlow.HOME); }
            catch (RuntimeException | LinkageError unavailable) {
                Log.i(TAG, "Launcher widget sheet unavailable", unavailable);
                chooseLocal();
            }
        } catch (RuntimeException e) { fail(e); }
    }

    private void chooseLocal() {
        if (isFinishing() || isDestroyed() || flow.id <= 0 || localPicker != null) return;
        flow.stage = StackFlow.LOCAL;
        try {
            localPicker = StackPicker.show(this, widget -> {
                localPicker = null;
                if (isFinishing() || isDestroyed() || flow.stage != StackFlow.LOCAL) return;
                try {
                    handleResult(StackFlow.LOCAL, widget != null, 0,
                            widget == null ? null : widget.provider,
                            widget == null ? null : widget.getProfile());
                } catch (RuntimeException e) { fail(e); }
            });
        } catch (RuntimeException e) { fail(e); }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (panel == null || flow.id <= 0 || flow.stage != request) return;
        try {
            boolean ok = result == RESULT_OK;
            int returned = data == null ? 0 : data.getIntExtra(EXTRA_APPWIDGET_ID, 0);
            ComponentName provider = null;
            UserHandle profile = null;
            if (ok && data != null && request == StackFlow.HOME) {
                // The sheet can also return a drag token. A stack accepts taps only.
                ok = !data.getBooleanExtra("is_pending_widget_drag", false);
                provider = data.getParcelableExtra(COMPONENT);
                profile = data.getParcelableExtra(USER);
            }
            handleResult(request, ok, returned, provider, profile);
        } catch (RuntimeException e) { fail(e); }
    }

    private void handleResult(int request, boolean ok, int returned,
            ComponentName provider, UserHandle profile) {
        switch (flow.result(request, ok, returned, provider != null)) {
            case CANCEL:
                discard();
                refresh();
                break;
            case INVALID:
                if (request == StackFlow.HOME && returned == 0 && provider == null) chooseLocal();
                else fail(new IllegalStateException("Unexpected picker result"));
                break;
            case BIND_PROVIDER:
                bind(provider, profile == null ? Process.myUserHandle() : profile);
                break;
            case VERIFY:
                verify(0);
                break;
            default: break;
        }
    }

    private void bind(ComponentName provider, UserHandle profile) {
        Bundle options = sizeOptions();
        if (manager.bindAppWidgetIdIfAllowed(flow.id, profile, provider, options)) {
            flow.stage = StackFlow.CHECK_BOUND;
            verify(0);
        } else {
            Intent permission = new Intent(ACTION_APPWIDGET_BIND)
                    .putExtra(EXTRA_APPWIDGET_ID, flow.id)
                    .putExtra(EXTRA_APPWIDGET_PROVIDER, provider)
                    .putExtra(EXTRA_APPWIDGET_PROVIDER_PROFILE, profile)
                    .putExtra(EXTRA_APPWIDGET_OPTIONS, options);
            startActivityForResult(permission, StackFlow.BIND);
        }
    }

    static boolean reconfigurable(AppWidgetProviderInfo p) {
        return Build.VERSION.SDK_INT >= 28 && p != null && p.configure != null
                && (p.widgetFeatures & WIDGET_FEATURE_RECONFIGURABLE) != 0;
    }

    void configure(int id) {
        if (flow.id != 0 || id == base || !members().contains(id) || !reconfigurable(info(id))) return;
        try { host.startAppWidgetConfigureActivityForResult(this, id, 0, EDIT, null); }
        catch (RuntimeException e) {
            Toast.makeText(this, text("No se pudo abrir la configuración", "Couldn't open settings"),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void verify(int attempt) {
        if (isFinishing() || isDestroyed() || flow.id <= 0) return;
        try {
            AppWidgetProviderInfo p = info(flow.id);
            if (p == null || info(base) == null) {
                // Some providers publish the binding shortly after returning RESULT_OK.
                if (attempt < 4) {
                    main.postDelayed(() -> verify(attempt + 1), 80L << attempt);
                    return;
                }
                throw new IllegalStateException("No widget after binding");
            }
            boolean optional = Build.VERSION.SDK_INT >= 31 && reconfigurable(p)
                    && (p.widgetFeatures & WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0;
            if (flow.stage == StackFlow.CHECK_BOUND) manager.updateAppWidgetOptions(flow.id, sizeOptions());
            if (!flow.verify(p.configure != null && !optional)) {
                if (flow.stage == StackFlow.CONFIGURE)
                    host.startAppWidgetConfigureActivityForResult(this, flow.id, 0, StackFlow.CONFIGURE, null);
                return;
            }
            List<Integer> next = flow.append(base, members());
            int added = flow.id;
            stacks.save$lawnchair(this, base, next, added);
            flow.clear();
            refresh();
            panel.added();
        } catch (RuntimeException e) { fail(e); }
    }

    private void discard() {
        int id = flow.clear();
        if (id > 0 && id != base && !members().contains(id)) host.release(id);
    }

    private void fail(RuntimeException e) {
        Log.w(TAG, "Widget setup failed at stage " + flow.stage, e);
        boolean alternate = flow.stage == StackFlow.LOCAL;
        discard();
        refresh();
        panel.error(alternate);
    }

    void select(int id) {
        if (flow.id != 0 || (id != base && !members().contains(id))) return;
        stacks.select$lawnchair(this, base, id);
        restoreSelection = false;
        refresh();
    }

    void move(int id, int to) {
        List<Integer> next = members();
        if (flow.id != 0 || to < 0 || to >= next.size() || !next.remove(Integer.valueOf(id))) return;
        next.add(to, id);
        stacks.save$lawnchair(this, base, next, selected());
        refresh();
    }

    void remove(int id) {
        List<Integer> next = members();
        if (flow.id != 0 || id == base || !next.contains(id)) return;
        releaseRemoved();
        removed = id;
        removedAt = next.indexOf(id);
        restoreSelection = selected() == id;
        next.remove(removedAt);
        int active = restoreSelection ? (removedAt > 0 ? next.get(removedAt - 1) : base) : selected();
        stacks.save$lawnchair(this, base, next, active);
        refresh();
        offerUndo();
    }

    private void offerUndo() {
        panel.undo(this::undo);
        main.postDelayed(expire, 7500);
    }

    private void undo() {
        main.removeCallbacks(expire);
        List<Integer> next = members();
        int id = removed;
        if (id > 0 && info(id) != null && !next.contains(id) && next.size() < StackFlow.LIMIT - 1) {
            next.add(Math.min(removedAt, next.size()), id);
            removed = 0;
            stacks.save$lawnchair(this, base, next, restoreSelection ? id : selected());
        } else releaseRemoved();
        panel.hideUndo();
        refresh();
    }

    private void releaseRemoved() {
        main.removeCallbacks(expire);
        if (removed > 0 && removed != base && !members().contains(removed)) host.release(removed);
        removed = 0;
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("id", flow.id);
        out.putInt("stage", flow.stage);
        out.putInt("removed", removed);
        out.putInt("index", removedAt);
        out.putBoolean("restore", restoreSelection);
        super.onSaveInstanceState(out);
    }

    @Override protected void onDestroy() {
        main.removeCallbacksAndMessages(null);
        if (localPicker != null) localPicker.dismiss();
        if (isFinishing()) {
            discard();
            releaseRemoved();
        }
        if (panel != null) panel.destroy();
        super.onDestroy();
    }
}
