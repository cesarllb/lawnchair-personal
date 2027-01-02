package app.lawnchair.personal;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.SizeF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import app.lawnchair.hotseat.DockEditor;
import app.lawnchair.hotseat.DockWidgetPickerActivity;
import app.lawnchair.hotseat.DockWidgets;
import com.android.launcher3.Launcher;
import java.util.Collections;
import java.util.List;

/** One interactive sheet per compact search shortcut. */
public final class QuickWidgets extends Dialog implements Application.ActivityLifecycleCallbacks {
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final DockWidgets WIDGETS = DockWidgets.INSTANCE;
    private final Activity owner;
    private final int position;
    private final QuickWidgetGroup group;
    private final FolderTheme theme;
    private final boolean es;
    private final String[] sizes;
    private final LinearLayout page;
    private final ScrollView scroll;
    private final TextView subtitle;
    private final Button mode, add;
    private AppWidgetHost host;
    private Dialog prompt;
    private boolean editing;
    private int picking = -1;

    public static void show(Context context, int position) {
        if (position >= 0 && position < 4) open(context, QuickShortcuts.logical(context, position), position, false, null);
    }
    public static void edit(Context context, int position) {
        if (position >= 0 && position < 4) open(context, QuickShortcuts.logical(context, position), position, true, null);
    }
    static void configure(Context context, int slot, int position, Runnable closed) {
        open(context, slot, position, true, closed);
    }
    public static int count(Context context, int slot) {
        return slot < 0 || slot >= 4 ? 0 : new QuickWidgetGroup(WIDGETS.prefs(context), slot).items().size();
    }

    private static void open(Context context, int slot, int position, boolean edit, Runnable closed) {
        while (!(context instanceof Activity) && context instanceof ContextWrapper) {
            Context base = ((ContextWrapper) context).getBaseContext();
            if (base == context) return;
            context = base;
        }
        if (!(context instanceof Activity) || slot < 0 || slot >= 4) return;
        Activity owner = (Activity) context;
        if (owner.isFinishing() || owner.isDestroyed()) return;
        QuickWidgets dialog = new QuickWidgets(owner, slot, position, closed != null);
        dialog.editing = edit || dialog.group.items().isEmpty();
        if (dialog.editing && !dialog.editable()) {
            dialog.message(dialog.str("Desbloquea el escritorio para editar widgets.",
                    "Unlock the home screen to edit widgets."));
            return;
        }
        if (closed != null) dialog.setOnDismissListener(d -> closed.run());
        dialog.show();
        dialog.getWindow().setLayout(Math.min(dialog.dp(560),
                dialog.dp(context.getResources().getConfiguration().screenWidthDp)), WRAP);
    }

    private boolean editable() {
        return !owner.isDestroyed() && !owner.isFinishing() && (!(owner instanceof Launcher)
                || DockEditor.INSTANCE.canEdit$lawnchair((Launcher) owner));
    }

    private String str(String spanish, String english) { return es ? spanish : english; }
    private int dp(float value) { return theme.dp(value); }
    private void message(String text) { Toast.makeText(owner, text, Toast.LENGTH_SHORT).show(); }

    private QuickWidgets(Activity owner, int slot, int position, boolean configuring) {
        super(owner);
        this.owner = owner;
        this.position = position;
        group = new QuickWidgetGroup(WIDGETS.prefs(owner), slot);
        Context c = getContext();
        theme = new FolderTheme(c);
        Configuration config = c.getResources().getConfiguration();
        es = "es".equals(config.getLocales().get(0).getLanguage());
        sizes = es ? new String[]{"Automática", "Compacta", "Media", "Grande", "Extra grande"}
                : new String[]{"Automatic", "Compact", "Medium", "Large", "Extra large"};
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setOwnerActivity(owner);
        setCanceledOnTouchOutside(true);
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        window.setDimAmount(.42f);
        LinearLayout root = new LinearLayout(c) {
            @Override protected void onMeasure(int w, int h) {
                int available = getResources().getConfiguration().screenHeightDp;
                int max = dp(Math.min(760, Math.max(196, available - (available < 460 ? 16 : 56))));
                if (MeasureSpec.getMode(h) != MeasureSpec.UNSPECIFIED) max = Math.min(max, MeasureSpec.getSize(h));
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST));
            }
        };
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, dp(8), 0, dp(10));
        float corner = dp(28);
        GradientDrawable surface = theme.box(theme.surface, 0);
        surface.setCornerRadii(new float[]{corner, corner, corner, corner, 0, 0, 0, 0});
        root.setBackground(surface);
        LinearLayout header = row();
        header.setPaddingRelative(dp(18), dp(4), dp(8), dp(10));
        LinearLayout heading = column();
        heading.addView(theme.text("Widgets", 21, theme.ink, true));
        subtitle = theme.text("", 13, theme.quiet, false);
        subtitle.setPadding(0, dp(3), 0, 0);
        heading.addView(subtitle);
        header.addView(heading, weight());
        mode = button("", () -> {
            if (!editable()) { dismiss(); return; }
            editing = !editing;
            render(-1);
        });
        header.addView(mode);
        header.addView(symbol(FolderTheme.CLOSE, str("Cerrar", "Close"), this::dismiss), dp(48), dp(48));
        root.addView(header, MATCH, WRAP);
        if (configuring) {
            TextView notice = theme.text(str("Los cambios en los widgets se guardan al momento.",
                    "Changes to widgets are saved immediately."), 13, theme.quiet, false);
            notice.setPadding(dp(18), 0, dp(18), dp(8));
            root.addView(notice, MATCH, WRAP);
        }
        scroll = new WidgetScroll(c);
        page = column();
        page.setPadding(dp(12), 0, dp(12), dp(2));
        scroll.addView(page, MATCH, WRAP);
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH, WRAP, 1));
        add = button(str("+  Añadir widget", "+  Add widget"), () -> pick(group.empty(), 0));
        add.setTextColor(theme.onAccent);
        add.setBackground(theme.touch(theme.accent, 24));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.setMargins(dp(16), dp(6), dp(16), dp(4));
        root.addView(add, lp);
        setContentView(root);
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(getContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private LinearLayout.LayoutParams weight() { return new LinearLayout.LayoutParams(0, WRAP, 1); }

    private Button button(String label, Runnable action) {
        Button button = theme.button(label, action);
        button.setTextColor(theme.accent);
        button.setPadding(dp(12), dp(6), dp(12), dp(6));
        button.setBackground(theme.touch(Color.TRANSPARENT, 20));
        return button;
    }

    private ImageButton symbol(int type, String label, Runnable action) {
        ImageButton button = new ImageButton(getContext());
        button.setBackground(new InsetDrawable(theme.touch(theme.segment, 24), dp(5)));
        button.setImageDrawable(theme.symbol(type, theme.ink, 21));
        button.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        button.setContentDescription(label);
        button.setTooltipText(label);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    @Override protected void onStart() {
        super.onStart();
        owner.getApplication().registerActivityLifecycleCallbacks(this);
        render(-1);
    }

    @Override protected void onStop() {
        owner.getApplication().unregisterActivityLifecycleCallbacks(this);
        if (prompt != null) prompt.dismiss();
        stopHost();
        super.onStop();
    }

    private void stopHost() {
        if (host == null) return;
        try {
            host.stopListening();
        } catch (RuntimeException unavailable) {
            // A stopped profile may have already dropped the listener.
        }
        host = null;
    }

    private void render(int focus) {
        stopHost();
        page.removeAllViews();
        List<Integer> items = group.items();
        if (items.isEmpty()) editing = true;
        subtitle.setText(str("Acceso ", "Shortcut ") + (position + 1) + "  ·  " + items.size()
                + str(" de ", " of ") + QuickWidgetGroup.LIMIT);
        mode.setVisibility(!items.isEmpty() && editable() ? View.VISIBLE : View.GONE);
        mode.setText(editing ? str("Listo", "Done") : str("Editar", "Edit"));
        add.setVisibility(editing && items.size() < QuickWidgetGroup.LIMIT ? View.VISIBLE : View.GONE);
        if (items.isEmpty()) {
            TextView empty = theme.text(str("Añade widgets de correo, calendario o bolsa. Podrás consultarlos juntos desde este acceso.",
                    "Add mail, calendar or stock widgets. Open this shortcut to see them together."), 16, theme.quiet, false);
            empty.setBackground(theme.box(theme.card, 22));
            empty.setPadding(dp(20), dp(24), dp(20), dp(24));
            page.addView(empty, MATCH, WRAP);
        }
        if (!editing) host = new AppWidgetHost(owner, group.hostId());
        for (int position = 0; position < items.size(); ++position) {
            int index = items.get(position);
            AppWidgetProviderInfo provider = WIDGETS.info(owner, group.key(index));
            CharSequence name = WIDGETS.labelForProvider(owner, provider);
            String label = name == null ? str("Widget no disponible", "Unavailable widget") : name.toString();
            LinearLayout card = column();
            card.setBackground(theme.box(theme.card, 22));
            card.setClipToOutline(true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
            lp.bottomMargin = dp(10);
            page.addView(card, lp);
            LinearLayout title = row();
            title.setPaddingRelative(dp(14), dp(4), dp(6), dp(4));
            title.setMinimumHeight(dp(44));
            if (provider != null) {
                try {
                    ImageView image = new ImageView(getContext());
                    image.setImageDrawable(provider.loadIcon(owner, 0));
                    title.addView(image, dp(24), dp(24));
                } catch (RuntimeException gone) {
                    // The profile or package can disappear while the sheet opens.
                }
            }
            TextView text = theme.text(label, 15, theme.ink, true);
            text.setMaxLines(2);
            text.setEllipsize(TextUtils.TruncateAt.END);
            text.setPaddingRelative(dp(9), 0, dp(6), 0);
            title.addView(text, weight());
            card.addView(title, MATCH, WRAP);
            if (editing) editor(card, title, index, position, items.size(), label);
            else widget(card, provider, index);
        }
        if (host != null) {
            try {
                host.startListening();
            } catch (RuntimeException unavailable) {
                message(str("No se pudieron activar las actualizaciones.", "Could not start widget updates."));
            }
        }
        int row = items.indexOf(focus);
        scroll.post(() -> {
            if (row < 0) scroll.scrollTo(0, 0);
            else if (row < page.getChildCount()) {
                View target = page.getChildAt(row);
                if (target.getTop() < scroll.getScrollY()) scroll.smoothScrollTo(0, target.getTop());
                else if (target.getBottom() > scroll.getScrollY() + scroll.getHeight())
                    scroll.smoothScrollTo(0, target.getBottom() - scroll.getHeight());
            }
        });
    }

    private void widget(LinearLayout card, AppWidgetProviderInfo provider, int index) {
        if (provider != null) {
            try {
                AppWidgetHostView view = host.createView(owner, group.id(index), provider);
                int height = QuickWidgetGroup.heightDp(provider, theme.density, group.size(index));
                view.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                    if (r - l != or - ol || b - t != ob - ot) updateSize(view);
                });
                card.addView(view, MATCH, dp(height));
                return;
            } catch (RuntimeException unavailable) {
                // Keep unavailable IDs so the user can unlock a profile or replace the widget.
            }
        }
        TextView fallback = theme.text(str("Comprueba la aplicación o desbloquea su perfil.",
                "Check the app or unlock its profile."), 14, theme.quiet, false);
        fallback.setPadding(dp(16), dp(4), dp(16), dp(16));
        card.addView(fallback, MATCH, WRAP);
    }

    private void updateSize(AppWidgetHostView view) {
        float w = view.getWidth() / theme.density, h = view.getHeight() / theme.density;
        if (w <= 0 || h <= 0) return;
        try {
            if (Build.VERSION.SDK_INT >= 31)
                view.updateAppWidgetSize(new Bundle(), Collections.singletonList(new SizeF(w, h)));
            else view.updateAppWidgetSize(new Bundle(), (int) w, (int) h, (int) w, (int) h);
        } catch (RuntimeException ignored) {
            // Preserve the last RemoteViews if the provider goes away.
        }
    }

    private void editor(LinearLayout card, LinearLayout title, int index, int position, int count, String label) {
        int id = group.id(index);
        if (count > 1) {
            for (int direction : new int[]{-1, 1}) {
                String action = direction < 0 ? str("Subir", "Move up") : str("Bajar", "Move down");
                ImageButton move = symbol(FolderTheme.NEXT, action + " · " + label, () -> {
                    if (!editable() || id != group.id(index)) return;
                    group.move(index, direction);
                    render(index);
                });
                move.setRotation(90 * direction);
                move.setEnabled(position + direction >= 0 && position + direction < count);
                move.setAlpha(move.isEnabled() ? 1 : .3f);
                title.addView(move, dp(48), dp(48));
            }
        }
        Button height = button(str("Altura · ", "Height · ") + sizes[group.size(index)], () -> {
            if (!editable() || id != group.id(index)) return;
            prompt = PersonalPopup.choose(getContext(), str("Altura del widget", "Widget height"),
                    sizes, group.size(index), which -> {
                        if (!editable() || id != group.id(index)) return;
                        group.resize(index, which);
                        render(index);
                    });
        });
        height.setBackground(new InsetDrawable(theme.touch(theme.selected, 16), dp(12), dp(2), dp(12), dp(2)));
        height.setPadding(dp(18), dp(6), dp(18), dp(6));
        card.addView(height, MATCH, WRAP);
        LinearLayout controls = row();
        controls.addView(button(str("Cambiar", "Replace"), () -> pick(index, id)), weight());
        controls.addView(button(str("Quitar", "Remove"), () -> {
            if (!editable() || group.id(index) != id) return;
            prompt = PersonalPopup.confirm(getContext(), label,
                    str("¿Quitar este widget del grupo?", "Remove this widget from the group?"),
                    str("Quitar", "Remove"), () -> {
                        if (!editable() || group.id(index) != id) return;
                        WIDGETS.replace(owner, new AppWidgetHost(owner, group.hostId()), group.key(index), 0);
                        render(-1);
                    });
        }), weight());
        card.addView(controls, MATCH, WRAP);
    }

    private void pick(int index, int expected) {
        if (picking >= 0 || !editable() || index < 0 || index >= QuickWidgetGroup.LIMIT
                || group.id(index) != expected) return;
        picking = index;
        try {
            DockWidgetPickerActivity.Companion.open$lawnchair(owner, group.key(index), null);
        } catch (RuntimeException unavailable) {
            picking = -1;
            message(str("No se pudo abrir el selector.", "Could not open the widget picker."));
        }
    }

    @Override public void onActivityPaused(Activity a) {
        if (a == owner && picking < 0) dismiss();
    }

    @Override public void onActivityResumed(Activity a) {
        if (a != owner || picking < 0 || !isShowing()) return;
        int index = picking;
        picking = -1;
        if (editable()) render(index);
        else dismiss();
    }

    @Override public void onActivityDestroyed(Activity a) { if (a == owner) dismiss(); }
    @Override public void onActivityStarted(Activity a) {}
    @Override public void onActivityStopped(Activity a) {}
    @Override public void onActivityCreated(Activity a, Bundle state) {}
    @Override public void onActivitySaveInstanceState(Activity a, Bundle state) {}

    /** Let embedded mail and calendar lists own a drag while they have more
     * rows in that direction. Headers and margins always scroll the group. */
    private static final class WidgetScroll extends ScrollView {
        private final int slop;
        private View nested;
        private float start;
        private boolean childDrag;

        WidgetScroll(Context context) {
            super(context);
            slop = ViewConfiguration.get(context).getScaledTouchSlop();
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    childDrag = false;
                    start = event.getY();
                    nested = find(getChildAt(0), event.getX(), start + getScrollY());
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (childDrag) return false;
                    if (nested != null && Math.abs(start - event.getY()) > slop) {
                        childDrag = nested.canScrollVertically(start > event.getY() ? 1 : -1);
                        nested = null;
                        if (childDrag) return false;
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    nested = null;
                    childDrag = false;
                    break;
            }
            return super.onInterceptTouchEvent(event);
        }

        private static View find(View view, float x, float y) {
            if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) view;
                for (int i = group.getChildCount() - 1; i >= 0; --i) {
                    View v = group.getChildAt(i);
                    float dx = x + view.getScrollX() - v.getX(), dy = y + view.getScrollY() - v.getY();
                    if (v.getVisibility() != VISIBLE || dx < 0 || dx >= v.getWidth() || dy < 0 || dy >= v.getHeight())
                        continue;
                    View scrolling = find(v, dx, dy);
                    if (scrolling != null) return scrolling;
                }
            }
            return view.canScrollVertically(-1) || view.canScrollVertically(1) ? view : null;
        }
    }
}
