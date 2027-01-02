package app.lawnchair.personal;

import android.animation.ValueAnimator;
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
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.SizeF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.accessibility.AccessibilityManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.AbsSeekBar;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import app.lawnchair.personal.WidgetGrid.Box;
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
    private final boolean es, compact, narrow;
    private final TextView notice;
    private final String[] sizes;
    private final LinearLayout page;
    private final ScrollView scroll;
    private final LinearLayout sheet;
    private final DockPopup popup;
    private final WidgetPull pull;
    private final int[] origin = new int[2];
    private VelocityTracker velocity;
    private boolean captured, settling;
    private final TextView subtitle;
    private final Button mode, add;
    private final LinearLayout tools;
    private WidgetBoard board;
    private String[] labels;
    private AppWidgetHost host;
    private Dialog prompt;
    private boolean editing;
    private int picking = -1;

    public static void show(Context context, int position) {
        if (position >= 0 && position < QuickShortcuts.count(context)) {
            open(context, QuickShortcuts.logical(context, position), position, false, null);
        }
    }
    public static void edit(Context context, int position) {
        if (position >= 0 && position < QuickShortcuts.count(context)) {
            open(context, QuickShortcuts.logical(context, position), position, true, null);
        }
    }
    static void configure(Context context, int slot, int position, Runnable closed) {
        // A draft can expose more positions before the user saves the bar.
        open(context, slot, position, true, closed);
    }
    public static int count(Context context, int slot) {
        return slot < 0 || slot >= QuickAction.SLOTS ? 0 : new QuickWidgetGroup(WIDGETS.prefs(context), slot).items().size();
    }

    private static void open(Context context, int slot, int position, boolean edit, Runnable closed) {
        while (!(context instanceof Activity) && context instanceof ContextWrapper) {
            Context base = ((ContextWrapper) context).getBaseContext();
            if (base == context) return;
            context = base;
        }
        if (!(context instanceof Activity) || slot < 0 || slot >= QuickAction.SLOTS
                || position < 0 || position >= QuickAction.SLOTS) return;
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
        dialog.getWindow().setLayout(MATCH, MATCH);
    }

    private boolean editable() {
        return !owner.isDestroyed() && !owner.isFinishing() && (!(owner instanceof Launcher)
                || DockEditor.INSTANCE.canEdit$lawnchair((Launcher) owner));
    }

    private String str(String spanish, String english) { return es ? spanish : english; }
    private int dp(float value) { return theme.dp(value); }
    private void message(String text) { Toast.makeText(owner, text, Toast.LENGTH_SHORT).show(); }

    private QuickWidgets(Activity owner, int slot, int position, boolean configuring) {
        super(owner, FolderTheme.isDark(owner) ? android.R.style.Theme_Material_Dialog
                : android.R.style.Theme_Material_Light_Dialog);
        this.owner = owner;
        this.position = position;
        group = new QuickWidgetGroup(WIDGETS.prefs(owner), slot);
        Context c = getContext();
        theme = new FolderTheme(c);
        Configuration config = c.getResources().getConfiguration();
        es = "es".equals(config.getLocales().get(0).getLanguage());
        compact = config.screenHeightDp < 460;
        narrow = Math.min(560, config.screenWidthDp) / config.fontScale < 336;
        sizes = es ? new String[]{"Automática", "Compacta", "Media", "Grande", "Extra grande"}
                : new String[]{"Automatic", "Compact", "Medium", "Large", "Extra large"};
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setOwnerActivity(owner);
        setCanceledOnTouchOutside(true);
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        window.setDimAmount(.42f);
        pull = new WidgetPull(ViewConfiguration.get(c).getScaledTouchSlop(), theme.density);
        sheet = new LinearLayout(c) {
            @Override protected void onMeasure(int w, int h) {
                if (MeasureSpec.getMode(h) == MeasureSpec.EXACTLY) {
                    super.onMeasure(w, h);
                    return;
                }
                int available = getResources().getConfiguration().screenHeightDp;
                int max = dp(Math.min(760, Math.max(196, available - (available < 460 ? 16 : 56))));
                if (MeasureSpec.getMode(h) != MeasureSpec.UNSPECIFIED) max = Math.min(max, MeasureSpec.getSize(h));
                // Anchor the editing canvas while dragging the last card. In view mode
                // a single small widget still wraps its contents at the bottom.
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(max,
                        editing && board != null ? MeasureSpec.EXACTLY : MeasureSpec.AT_MOST));
            }
        };
        sheet.setOrientation(LinearLayout.VERTICAL);
        if (Build.VERSION.SDK_INT >= 29) sheet.setForceDarkAllowed(false);
        sheet.setPadding(0, dp(compact ? 4 : 10), 0, dp(compact ? 4 : 10));
        float corner = dp(28);
        GradientDrawable surface = theme.box(theme.surface, 0);
        surface.setCornerRadii(new float[]{corner, corner, corner, corner, 0, 0, 0, 0});
        sheet.setBackground(surface);
        if (!compact) {
            View handle = new View(c);
            handle.setBackground(theme.box(theme.muted, 3));
            handle.setAlpha(.55f);
            LinearLayout.LayoutParams handleSize = new LinearLayout.LayoutParams(dp(32), dp(4));
            handleSize.gravity = Gravity.CENTER_HORIZONTAL;
            sheet.addView(handle, handleSize);
        }
        LinearLayout header = row();
        header.setPaddingRelative(dp(18), dp(compact ? 0 : 8), dp(8), dp(compact ? 4 : 10));
        LinearLayout heading = column();
        TextView title = theme.text("Widgets", compact ? 18 : 22, theme.ink, true);
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        title.setSingleLine();
        title.setEllipsize(TextUtils.TruncateAt.END);
        heading.addView(title);
        subtitle = theme.text("", 13, theme.quiet, false);
        subtitle.setSingleLine();
        subtitle.setEllipsize(TextUtils.TruncateAt.END);
        subtitle.setPadding(0, dp(3), 0, 0);
        heading.addView(subtitle);
        header.addView(heading, weight());
        mode = button("", () -> {
            if (!editable()) { dismiss(); return; }
            editing = !editing;
            render(-1);
        });
        mode.setMinWidth(dp(48));
        mode.setPadding(dp(narrow ? 12 : 16), dp(4), dp(narrow ? 12 : 16), dp(4));
        header.addView(mode);
        header.addView(symbol(FolderTheme.CLOSE, str("Cerrar", "Close"), this::dismiss), dp(48), dp(48));
        sheet.addView(header, MATCH, WRAP);
        notice = configuring ? theme.text(str("Los cambios en los widgets se guardan al momento.",
                "Changes to widgets are saved immediately."), 13, theme.quiet, false) : null;
        if (notice != null) notice.setPadding(dp(6), 0, dp(6), dp(10));
        scroll = new WidgetScroll(c);
        page = column();
        page.setPadding(dp(12), 0, dp(12), dp(2));
        scroll.addView(page, MATCH, WRAP);
        sheet.addView(scroll, new LinearLayout.LayoutParams(MATCH, WRAP, 1));
        tools = row();
        tools.setPadding(dp(12), dp(compact ? 0 : 6), dp(12), 0);
        sheet.addView(tools, MATCH, WRAP);
        add = button(str("Añadir widget", "Add widget"), () -> pick(group.empty(), 0));
        add.setCompoundDrawablesRelative(glyph(WidgetSymbol.PLUS, theme.onAccent, 21), null, null, null);
        add.setCompoundDrawablePadding(dp(8));
        add.setTextColor(theme.onAccent);
        add.setBackground(theme.touch(theme.accent, 24));
        add.setMinHeight(dp(compact ? 48 : 52));
        add.setPaddingRelative(dp(18), dp(6), dp(18), dp(6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, WRAP);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.setMargins(dp(12), dp(6), dp(12), dp(compact ? 0 : 4));
        sheet.addView(add, lp);
        popup = new DockPopup(this, theme, sheet, header, slot, true, this::editable);
        popup.onPauseSizes(paused -> {
            if (board != null) board.pauseSizes(paused);
        });
        popup.onWidth(width -> {
            boolean small = width < dp(350 * config.fontScale);
            if (!editing) {
                String label = small ? "" : str("Editar", "Edit");
                if (!label.contentEquals(mode.getText())) mode.setText(label);
                int pad = dp(small ? 12 : 16);
                if (mode.getPaddingLeft() != pad) mode.setPadding(pad, dp(4), pad, dp(4));
            }
            int titleSize = dp((small || compact ? 18 : 22) * config.fontScale);
            if (Math.round(title.getTextSize()) != titleSize)
                title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, titleSize);
            subtitle.setVisibility(!editing && width < dp(298 * config.fontScale) ? View.GONE : View.VISIBLE);
        });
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

    private Drawable glyph(int type, int color, int size) {
        return new WidgetSymbol(type, color, dp(size));
    }

    private ImageButton symbol(int type, String label, Runnable action) {
        return iconButton(theme.symbol(type, theme.ink, 21), label, theme.segment, action);
    }

    private ImageButton iconButton(Drawable icon, String label, int background, Runnable action) {
        ImageButton button = new ImageButton(getContext());
        button.setBackgroundTintList(null);
        button.setImageTintList(null);
        button.setPadding(0, 0, 0, 0);
        button.setBackground(new InsetDrawable(theme.touch(background, 24), dp(4)));
        button.setImageDrawable(icon);
        button.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        button.setContentDescription(label);
        button.setTooltipText(label);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    // The dialog's coordinates stay fixed while the sheet follows the finger.
    // Decide scroll ownership on DOWN, before a widget can hit its top edge.
    private boolean canPull(MotionEvent event) {
        if (editing || popup.editing() || picking >= 0 || event.getPointerCount() != 1) return false;
        AccessibilityManager access = getContext().getSystemService(AccessibilityManager.class);
        if (access != null && access.isTouchExplorationEnabled()) return false;
        sheet.getLocationInWindow(origin);
        float x = event.getX() - origin[0], y = event.getY() - origin[1];
        return x >= 0 && y >= 0 && x < sheet.getWidth() && y < sheet.getHeight()
                && WidgetScroll.atTop(sheet, x, y);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (settling) return true;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (captured) sheet.setTranslationY(0);
            resetPull();
            if (canPull(event)) {
                pull.begin(event.getX(), event.getY(), true);
                velocity = VelocityTracker.obtain();
            }
        }
        if (velocity == null) return super.dispatchTouchEvent(event);
        if (action == MotionEvent.ACTION_CANCEL || event.getPointerCount() != 1 || editing || picking >= 0) {
            boolean owned = captured;
            resetPull();
            if (!owned) return super.dispatchTouchEvent(event);
            settle(false);
            return true;
        }
        velocity.addMovement(event);
        if ((action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP)
                && pull.move(event.getX(), event.getY())) {
            if (!captured) {
                // Cancel the child's press exactly once so releasing a dragged
                // mail row, for example, can't also launch that message.
                captured = true;
                MotionEvent cancel = MotionEvent.obtain(event);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
            }
            sheet.setTranslationY(Math.min(sheet.getHeight(), pull.distance()));
            if (action == MotionEvent.ACTION_UP) {
                velocity.computeCurrentVelocity(1000);
                boolean close = pull.finish(velocity.getYVelocity(), sheet.getHeight());
                resetPull();
                settle(close);
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP) resetPull();
        // Keep receiving moves even if a blank part of the header ignored DOWN.
        return super.dispatchTouchEvent(event) || action == MotionEvent.ACTION_DOWN;
    }

    private void settle(boolean close) {
        // A floating panel may have a gap below it. Slide beyond the window.
        float target = close ? Math.max(sheet.getHeight(), popup.getHeight() - sheet.getTop()) : 0;
        if (!ValueAnimator.areAnimatorsEnabled() || sheet.getTranslationY() == target) {
            sheet.setTranslationY(target);
            if (close) dismiss();
            return;
        }
        settling = true;
        sheet.animate().translationY(target).setDuration(close ? 175 : 150)
                .setInterpolator(new DecelerateInterpolator(1.5f)).withEndAction(() -> {
                    settling = false;
                    if (close && isShowing()) dismiss();
                }).start();
    }

    private void resetPull() {
        if (velocity != null) velocity.recycle();
        velocity = null;
        pull.reset();
        captured = false;
    }

    @Override public void cancel() {
        if (!popup.cancelEdit()) super.cancel();
    }

    @Override protected void onStart() {
        super.onStart();
        owner.getApplication().registerActivityLifecycleCallbacks(this);
        render(-1);
    }

    @Override protected void onStop() {
        owner.getApplication().unregisterActivityLifecycleCallbacks(this);
        sheet.animate().cancel();
        sheet.setTranslationY(0);
        settling = false;
        resetPull();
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
        boolean allowed = !items.isEmpty() && editable();
        popup.contentEditor(editing, allowed);
        mode.setVisibility(allowed ? View.VISIBLE : View.GONE);
        String modeLabel = editing ? str("Listo", "Done") : str("Editar", "Edit");
        mode.setContentDescription(modeLabel);
        mode.setTooltipText(modeLabel);
        mode.setText(narrow ? "" : modeLabel);
        mode.setTextColor(editing ? theme.onAccent : theme.accent);
        mode.setBackground(theme.touch(editing ? theme.accent : theme.selected, 24));
        mode.setCompoundDrawablePadding(dp(narrow ? 0 : 6));
        mode.setCompoundDrawablesRelative(editing ? glyph(WidgetSymbol.DONE, theme.onAccent, 20)
                : theme.symbol(FolderTheme.EDIT, theme.accent, 20), null, null, null);
        board = null;
        tools.removeAllViews();
        tools.setVisibility(editing && !items.isEmpty() ? View.VISIBLE : View.GONE);
        add.setVisibility(editing && items.size() < QuickWidgetGroup.LIMIT && (!compact || items.isEmpty())
                ? View.VISIBLE : View.GONE);
        if (editing && notice != null) page.addView(notice, MATCH, WRAP);
        if (items.isEmpty()) {
            emptyState();
            return;
        }
        if (editing) {
            TextView tip = theme.text(str("Toca un widget y arrástralo para moverlo. Tira de la esquina para cambiar el tamaño.",
                    "Tap a widget and drag it to move. Drag its corner to resize."), 14, theme.quiet, false);
            tip.setPadding(dp(6), 0, dp(6), dp(12));
            page.addView(tip, MATCH, WRAP);
        }
        host = new AppWidgetHost(owner, group.hostId());
        AppWidgetProviderInfo[] providers = new AppWidgetProviderInfo[items.size()];
        labels = new String[items.size()];
        int[] defaults = new int[items.size()];
        for (int i = 0; i < items.size(); i++) {
            int index = items.get(i);
            providers[i] = WIDGETS.info(owner, group.key(index));
            defaults[i] = defaultHeight(providers[i], group.size(index));
        }
        board = new WidgetBoard(theme, scroll, group, items, defaults, focus, editing, new WidgetBoard.Listener() {
            @Override public boolean canEdit() { return editing && picking < 0 && isShowing() && editable(); }
            @Override public void stale() { dismiss(); }
            @Override public void selected(int at) { editor(); }
        });
        page.addView(board, MATCH, WRAP);
        for (int at = 0; at < items.size(); ++at) {
            int index = items.get(at);
            AppWidgetProviderInfo provider = providers[at];
            CharSequence name = WIDGETS.labelForProvider(owner, provider);
            labels[at] = name == null ? str("Widget no disponible", "Unavailable widget") : name.toString();
            LinearLayout card = column();
            card.setBackground(theme.box(theme.card, 22));
            card.setClipToOutline(true);
            board.card(card, labels[at]);
            LinearLayout title = row();
            title.setPaddingRelative(dp(10), 0, dp(6), 0);
            title.setMinimumHeight(dp(44));
            if (provider != null) {
                try {
                    ImageView image = new ImageView(getContext());
                    image.setImageDrawable(provider.loadIcon(owner, 0));
                    image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                    title.addView(image, dp(28), dp(28));
                } catch (RuntimeException gone) {
                    // The profile or package can disappear while the sheet opens.
                }
            }
            TextView text = theme.text(labels[at], 14, theme.ink, true);
            text.setSingleLine();
            text.setEllipsize(TextUtils.TruncateAt.END);
            text.setPaddingRelative(dp(9), 0, dp(6), 0);
            title.addView(text, weight());
            card.addView(title, MATCH, dp(44));
            widget(card, provider, index, at);
        }
        if (editing) editor();
        if (host != null) {
            try {
                host.startListening();
            } catch (RuntimeException unavailable) {
                message(str("No se pudieron activar las actualizaciones.", "Could not start widget updates."));
            }
        }
        if (focus < 0) scroll.scrollTo(0, 0);
        else board.reveal();
    }

    private int defaultHeight(AppWidgetProviderInfo provider, int choice) {
        return provider == null ? 144 : 44 + QuickWidgetGroup.heightDp(provider, theme.density, choice);
    }

    private void emptyState() {
        LinearLayout empty = compact ? row() : column();
        empty.setBackground(theme.box(theme.card, 22));
        empty.setGravity(Gravity.CENTER);
        int pad = dp(compact ? 12 : 20);
        empty.setPadding(pad, pad, pad, pad);
        ImageView picture = new ImageView(getContext());
        picture.setImageDrawable(glyph(WidgetSymbol.EMPTY, theme.accent, compact ? 28 : 36));
        picture.setBackground(theme.box(theme.selected, 20));
        picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int size = dp(compact ? 48 : 64);
        empty.addView(picture, size, size);
        LinearLayout labels = column();
        labels.setPaddingRelative(dp(compact ? 14 : 0), dp(compact ? 0 : 12), 0, 0);
        TextView heading = theme.text(str("Tu grupo de widgets", "Your widget group"), 17, theme.ink, true);
        TextView hint = theme.text(str("Añade hasta seis widgets para consultarlos juntos.",
                "Add up to six widgets to see them together."), 14, theme.quiet, false);
        hint.setPadding(0, dp(5), 0, 0);
        if (!compact) {
            heading.setGravity(Gravity.CENTER);
            hint.setGravity(Gravity.CENTER);
        }
        labels.addView(heading, MATCH, WRAP);
        labels.addView(hint, MATCH, WRAP);
        empty.addView(labels, compact ? weight() : new LinearLayout.LayoutParams(MATCH, WRAP));
        page.addView(empty, MATCH, WRAP);
    }

    private void widget(LinearLayout card, AppWidgetProviderInfo provider, int index, int at) {
        if (provider != null) {
            try {
                AppWidgetHostView view = host.createView(owner, group.id(index), provider);
                board.host(at, view);
                card.addView(new FolderShelf.Fit(view), new LinearLayout.LayoutParams(MATCH, 0, 1));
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

    static void updateSize(AppWidgetHostView view, FolderTheme theme) {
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

    private void editor() {
        tools.removeAllViews();
        int index = board.index(), id = board.id();
        String label = labels[board.current()];
        Button adjust = button(str("Ajustar", "Adjust"), () -> {
            if (editable() && group.id(index) == id) adjustWidget(index, id, label);
        });
        adjust.setContentDescription(str("Tamaño y posición de ", "Size and position of ") + label);
        adjust.setBackground(theme.touch(theme.selected, 24));
        adjust.setCompoundDrawablesRelative(theme.symbol(FolderTheme.WIDE, theme.accent, 21),
                null, null, null);
        adjust.setCompoundDrawablePadding(dp(6));
        tools.addView(adjust, weight());
        ImageButton replace = iconButton(glyph(WidgetSymbol.REPLACE, theme.accent, 21),
                str("Cambiar", "Replace") + " · " + label, theme.surface, () -> pick(index, id));
        tools.addView(replace, dp(48), dp(48));
        ImageButton remove = iconButton(glyph(WidgetSymbol.REMOVE, theme.ink, 21),
                str("Quitar", "Remove") + " · " + label, theme.surface, () -> {
            if (!editable() || group.id(index) != id) return;
            prompt = PersonalPopup.confirm(getContext(), label,
                    str("¿Quitar este widget del grupo?", "Remove this widget from the group?"),
                    str("Quitar", "Remove"), () -> {
                        if (!editable() || group.id(index) != id) return;
                        WIDGETS.replace(owner, new AppWidgetHost(owner, group.hostId()), group.key(index), 0);
                        render(-1);
                    });
        });
        tools.addView(remove, dp(48), dp(48));
        if (compact && group.empty() >= 0) {
            tools.addView(iconButton(glyph(WidgetSymbol.PLUS, theme.onAccent, 22),
                    str("Añadir widget", "Add widget"), theme.accent, () -> pick(group.empty(), 0)), dp(48), dp(48));
        }
    }

    /** A short view can scroll the size choices independently of the close button. */
    private void adjustWidget(int index, int id, String widgetName) {
        if (prompt != null && prompt.isShowing()) return;
        Dialog picker = new Dialog(owner, FolderTheme.isDark(owner) ? android.R.style.Theme_Material_Dialog
                : android.R.style.Theme_Material_Light_Dialog);
        picker.requestWindowFeature(Window.FEATURE_NO_TITLE);
        picker.setOwnerActivity(owner);
        picker.setCanceledOnTouchOutside(true);
        Window window = picker.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setDimAmount(.42f);
        String title = str("Tamaño y posición", "Size and position");
        picker.setTitle(title);
        LinearLayout panel = column();
        if (Build.VERSION.SDK_INT >= 29) panel.setForceDarkAllowed(false);
        panel.setBackground(theme.box(theme.surface, 28));
        panel.setPadding(dp(12), dp(8), dp(12), dp(12));
        LinearLayout header = row();
        LinearLayout heading = column();
        heading.setPaddingRelative(dp(6), dp(4), dp(4), dp(8));
        TextView name = theme.text(title, 19, theme.ink, true);
        if (Build.VERSION.SDK_INT >= 28) name.setAccessibilityHeading(true);
        heading.addView(name, MATCH, WRAP);
        TextView provider = theme.text(widgetName, 13, theme.quiet, false);
        provider.setPadding(0, dp(3), 0, 0);
        provider.setSingleLine();
        provider.setEllipsize(TextUtils.TruncateAt.END);
        heading.addView(provider, MATCH, WRAP);
        header.addView(heading, weight());
        header.addView(symbol(FolderTheme.CLOSE, str("Cerrar", "Close"), picker::dismiss), dp(48), dp(48));
        panel.addView(header, MATCH, WRAP);

        Configuration config = getContext().getResources().getConfiguration();
        int width = Math.min(480, config.screenWidthDp - 28);
        boolean stack = (width - 24) / config.fontScale < 290;
        ScrollView options = new ScrollView(getContext());
        LinearLayout content = column();
        options.addView(content, MATCH, WRAP);
        final Runnable[] refresh = new Runnable[4];
        for (int n = 0; n < refresh.length; n++) {
            final int field = n;
            LinearLayout step = row();
            TextView caption = theme.text("", 14, theme.ink, true);
            caption.setPaddingRelative(dp(8), 0, dp(4), 0);
            step.addView(caption, weight());
            String label = (es ? new String[]{"Ancho", "Alto", "Desde la izquierda", "Desde arriba"}
                    : new String[]{"Width", "Height", "From left", "From top"})[field];
            Button[] buttons = new Button[2];
            for (int i = 0; i < 2; i++) {
                int sign = 2*i-1;
                Button button = button(sign < 0 ? "−" : "+", () -> {
                    if (!editable() || !isShowing() || group.id(index) != id) { picker.dismiss(); return; }
                    Box old = board.bounds();
                    int w = old.w + (field == 0 ? sign : 0);
                    int h = old.h + (field == 1 ? sign * WidgetGrid.STEP : 0);
                    int x = old.x + (field == 2 ? sign : 0);
                    int y = old.y + (field == 3 ? sign * WidgetGrid.STEP : 0);
                    board.adjust(new Box(x, y, w, h));
                    for (Runnable update : refresh) update.run();
                });
                button.setContentDescription((sign < 0 ? str("Reducir ", "Decrease ")
                        : str("Aumentar ", "Increase ")) + label);
                button.setTextSize(20);
                button.setPadding(0, 0, 0, 0);
                button.setBackground(new InsetDrawable(theme.touch(theme.selected, 22), dp(3)));
                step.addView(button, dp(48), dp(48));
                buttons[i] = button;
            }
            refresh[n] = () -> {
                Box b = board.bounds();
                int value = new int[]{b.w,b.h,b.x,b.y}[field];
                String unit = field == 0 || field == 2 ? " / 12" : " dp";
                caption.setText(label + "   " + value + unit);
                buttons[0].setEnabled(value > new int[]{4,WidgetGrid.MIN_H,0,0}[field]);
                buttons[1].setEnabled(value < new int[]{12,WidgetGrid.MAX_H,12-b.w,WidgetGrid.END-b.h}[field]);
                for (Button button : buttons) button.setAlpha(button.isEnabled() ? 1 : .4f);
            };
            refresh[n].run();
            content.addView(step, MATCH, WRAP);
        }
        Button reset = button(str("Restablecer la lista", "Reset to list"), () -> {
            picker.dismiss();
            if (board.reset()) render(index);
            else dismiss();
        });
        reset.setBackground(theme.touch(theme.card, 24));
        content.addView(reset, MATCH, WRAP);
        TextView headingHeight = theme.text(str("Alturas rápidas", "Height presets"), 15, theme.ink, true);
        headingHeight.setPadding(dp(6), dp(16), 0, dp(4));
        content.addView(headingHeight, MATCH, WRAP);
        int current = group.size(index);
        AppWidgetProviderInfo info = WIDGETS.info(owner, group.key(index));
        if (Math.min(WidgetGrid.MAX_H, (defaultHeight(info, current)+7)/8*8) != board.bounds().h) current = -1;
        for (int choice = 0; choice < sizes.length;) {
            int columns = choice == 0 || stack ? 1 : 2;
            LinearLayout line = row();
            line.setPadding(0, dp(8), 0, 0);
            for (int col = 0; col < columns; col++) {
                int value = choice++;
                Button option = sizeButton(value, value == current, () -> {
                    picker.dismiss();
                    if (!isShowing() || !editable() || group.id(index) != id) return;
                    group.resize(index, value);
                    Box b = board.bounds();
                    board.adjust(new Box(b.x, b.y, b.w, (defaultHeight(info, value)+7)/8*8));
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH, 1);
                if (col > 0) lp.setMarginStart(dp(8));
                line.addView(option, lp);
            }
            content.addView(line, MATCH, WRAP);
        }
        TextView note = theme.text(str("El contenido se adapta a los tamaños que admite la app.",
                "Content adapts to the sizes supported by the app."), 13, theme.quiet, false);
        note.setPadding(dp(6), dp(12), dp(6), dp(4));
        content.addView(note, MATCH, WRAP);
        panel.addView(options, new LinearLayout.LayoutParams(MATCH, WRAP, 1));
        picker.setContentView(panel, new ViewGroup.LayoutParams(MATCH, WRAP));
        picker.setOnDismissListener(d -> { if (prompt == d) prompt = null; });
        prompt = picker;
        picker.show();
        window.setLayout(dp(width), WRAP);
    }

    private Button sizeButton(int choice, boolean selected, Runnable action) {
        Button button = button(sizes[choice], action);
        button.setSelected(selected);
        int color = selected ? theme.onAccent : theme.ink;
        button.setTextColor(color);
        button.setBackground(theme.touch(selected ? theme.accent : theme.card, selected ? 24 : 16));
        button.setPaddingRelative(dp(12), dp(8), dp(10), dp(8));
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setMinHeight(dp(compact ? 50 : 60));
        button.setCompoundDrawablePadding(dp(7));
        button.setCompoundDrawablesRelative(glyph(choice, selected ? color : theme.accent, 24), null,
                selected ? glyph(WidgetSymbol.DONE, color, 18) : null, null);
        return button;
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
    static final class WidgetScroll extends ScrollView {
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

        // Walk only the touched branch. A scrolled group blocks a body pull,
        // but its sibling header and handle remain available from any position.
        static boolean atTop(View view, float x, float y) {
            if (view.canScrollVertically(-1) || view instanceof AbsSeekBar
                    || view instanceof Button || view instanceof ImageButton) return false;
            if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) view;
                for (int i = group.getChildCount() - 1; i >= 0; --i) {
                    View child = group.getChildAt(i);
                    if (child.getVisibility() != VISIBLE) continue;
                    float dx = x + view.getScrollX() - child.getX(), dy = y + view.getScrollY() - child.getY();
                    dx /= child.getScaleX();
                    dy /= child.getScaleY();
                    if (dx >= 0 && dy >= 0 && dx < child.getWidth() && dy < child.getHeight())
                        return atTop(child, dx, dy);
                }
            }
            return true;
        }

        private static View find(View view, float x, float y) {
            if (view instanceof WidgetBoard && ((WidgetBoard) view).editing()) return null;
            if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) view;
                for (int i = group.getChildCount() - 1; i >= 0; --i) {
                    View v = group.getChildAt(i);
                    float dx = x + view.getScrollX() - v.getX(), dy = y + view.getScrollY() - v.getY();
                    dx /= v.getScaleX();
                    dy /= v.getScaleY();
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
