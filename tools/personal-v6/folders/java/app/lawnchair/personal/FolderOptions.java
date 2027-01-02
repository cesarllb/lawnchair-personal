package app.lawnchair.personal;

import static app.lawnchair.personal.FolderSession.*;

import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.InsetDrawable;
import android.text.TextUtils;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import app.lawnchair.hotseat.DockWidgetPickerActivity;
import app.lawnchair.hotseat.DockWidgets;
import app.lawnchair.studio.Ornament;
import com.android.launcher3.AbstractFloatingView;
import com.android.launcher3.Launcher;
import com.android.launcher3.folder.FolderIcon;
import java.util.function.IntConsumer;

/** A single editor for the long-press menu and the open folder's footer. */
public final class FolderOptions implements View.OnLongClickListener {
    private final Launcher launcher;
    private final FolderIcon icon;
    private final int first;

    public FolderOptions(Launcher launcher, FolderIcon icon) {
        this(launcher, icon, STYLE);
    }

    public FolderOptions(Launcher launcher, FolderIcon icon, int first) {
        this.launcher = launcher;
        this.icon = icon;
        this.first = first;
    }

    private static boolean spanish(Context context) {
        return "es".equals(context.getResources().getConfiguration().getLocales().get(0).getLanguage());
    }

    public static String title(Context context) {
        return spanish(context) ? "Editar carpeta" : "Edit folder";
    }

    @Override public boolean onLongClick(View view) {
        if (icon.mInfo == null || !icon.isAttachedToWindow() || launcher.isFinishing()
                || launcher.isDestroyed()) return true;
        AbstractFloatingView.closeAllOpenViews(launcher, false);
        FolderSession draft = new FolderSession(launcher, icon);
        if (draft.editable()) new Editor(draft).show(first);
        return true;
    }

    private static final class Editor {
        private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
        private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
        private static final Ornament[] TYPES = {Ornament.HALO, Ornament.FRAME, Ornament.WAVES,
                Ornament.STARS, Ornament.FLOWERS, Ornament.GEOMETRY};

        private final FolderSession d;
        private final Context c;
        private final boolean es;
        private final int accent;
        private final Dialog dialog;
        private final FolderTheme theme;
        private final FolderTabs rail;
        private final FolderTabs.Pages scroll;
        private final LinearLayout root, page;
        private final FrameLayout preview;
        private final Button save;
        private final boolean compact;
        private final int height;
        private final EditText name;
        private final FolderSample sample;
        private final TextView badge;
        private final ImageButton spin;
        private final int badgeWidth;
        private final OrnamentSwatch[] swatches = new OrnamentSwatch[TYPES.length];
        private final float[] hsv = new float[3];
        private int tab;
        private boolean picking;

        Editor(FolderSession draft) {
            d = draft;
            dialog = new Dialog(d.launcher);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            c = dialog.getContext();
            es = spanish(c);
            theme = new FolderTheme(c);
            accent = theme.accent;
            Color.colorToHSV(d.color == 0 ? accent : d.color, hsv);
            int available = c.getResources().getConfiguration().screenHeightDp;
            compact = available < 520 || c.getResources().getConfiguration().fontScale > 1.45f;
            height = dp(Math.min(760, Math.max(216, available - (compact ? 18 : 44))));
            root = column();
            root.setFocusableInTouchMode(true);
            GradientDrawable sheet = theme.box(theme.surface, 0);
            float radius = dp(30);
            sheet.setCornerRadii(new float[]{radius,radius,radius,radius,0,0,0,0});
            root.setBackground(sheet);
            root.setPadding(0, dp(6), 0, dp(8));

            LinearLayout header = new LinearLayout(c);
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setPadding(dp(12), dp(4), dp(12), dp(8));
            ImageButton close = new ImageButton(c);
            close.setBackground(new InsetDrawable(theme.touch(theme.card, 24), dp(5)));
            close.setImageDrawable(theme.symbol(FolderTheme.CLOSE, theme.ink, 22));
            close.setContentDescription(c.getString(android.R.string.cancel));
            close.setOnClickListener(v -> dialog.cancel());
            save = theme.button(str("Aplicar", "Apply"), this::apply);
            save.setBackground(new InsetDrawable(theme.touch(accent, 26), 0, dp(4), 0, dp(4)));
            save.setTextColor(theme.onAccent);
            save.setPadding(dp(16), dp(8), dp(16), dp(8));
            save.setSingleLine();
            TextView heading = theme.text(title(c), 19, theme.ink, true);
            heading.setGravity(Gravity.CENTER);
            heading.setMaxLines(2);
            heading.setEllipsize(TextUtils.TruncateAt.END);
            int side = Math.max(dp(64), (int)Math.ceil(save.getPaint().measureText(save.getText().toString())) + dp(32));
            LinearLayout leading = new LinearLayout(c);
            leading.addView(close, dp(48), dp(48));
            header.addView(leading, side, WRAP);
            header.addView(heading, new LinearLayout.LayoutParams(0, WRAP, 1));
            header.addView(save, side, WRAP);
            root.addView(header, MATCH, WRAP);

            sample = new FolderSample(c, d);
            preview = new FrameLayout(c);
            preview.setBackground(theme.box(0xff39364d, 23));
            preview.setClipToOutline(true);
            preview.addView(sample, MATCH, MATCH);
            int hero = dp(compact ? 168 : Math.min(242, Math.max(164, available * 29 / 100)));
            int screen = dp(Math.min(560, c.getResources().getConfiguration().screenWidthDp) - 32);
            int plate = Math.min((int) (screen * .54f), Math.round((hero - dp(46)) * .9f));
            badgeWidth = Math.max(dp(46), (screen - plate) / 2 - dp(13));
            badge = theme.text("", 12, Color.WHITE, true);
            badge.setBackground(theme.box(0xae100c25, 14));
            badge.setPadding(dp(9), dp(6), dp(9), dp(6));
            badge.setGravity(Gravity.CENTER);
            badge.setMaxWidth(badgeWidth);
            badge.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            FrameLayout.LayoutParams badgePosition = new FrameLayout.LayoutParams(WRAP, WRAP,
                    Gravity.TOP | Gravity.START);
            badgePosition.topMargin = dp(10);
            badgePosition.setMarginStart(dp(10));
            preview.addView(badge, badgePosition);
            spin = new ImageButton(c);
            spin.setImageDrawable(theme.symbol(FolderTheme.SPIN, Color.WHITE, 22));
            spin.setBackground(new InsetDrawable(theme.touch(0xae100c25, 24), dp(5)));
            spin.setContentDescription(str("Girar vista previa", "Rotate preview"));
            spin.setOnClickListener(v -> sample.advance());
            FrameLayout.LayoutParams spinPosition = new FrameLayout.LayoutParams(dp(48), dp(48),
                    Gravity.TOP | Gravity.END);
            spinPosition.topMargin = dp(4);
            spinPosition.setMarginEnd(dp(4));
            preview.addView(spin, spinPosition);
            name = new EditText(c);
            name.setSingleLine(true);
            name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            name.setImeOptions(EditorInfo.IME_ACTION_DONE);
            name.setHint(str("Nombre de la carpeta", "Folder name"));
            name.setContentDescription(name.getHint());
            name.setText(d.initialName);
            name.setTextSize(17);
            name.setTextColor(Color.WHITE);
            name.setHintTextColor(0xffe5e1f2);
            name.setTypeface(theme.medium);
            name.setGravity(Gravity.CENTER);
            name.setMaxWidth(dp(Math.max(140, c.getResources().getConfiguration().screenWidthDp - 90)));
            name.setCompoundDrawablesRelative(null, null, theme.symbol(FolderTheme.EDIT, Color.WHITE, 17), null);
            name.setCompoundDrawablePadding(dp(9));
            name.setBackgroundTintList(null);
            name.setBackground(new InsetDrawable(theme.box(0xb8100c25, 20), 0, dp(2), 0, dp(8)));
            name.setHighlightColor(0xff574e75);
            name.setMinHeight(dp(48));
            name.setPadding(dp(20), 0, dp(20), dp(6));
            name.setOnEditorActionListener((field, action, event) -> {
                if (action != EditorInfo.IME_ACTION_DONE) return false;
                finishName();
                return true;
            });
            preview.addView(name, new FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM));

            String[] titles = es ? new String[]{"Tamaño", "Estilos", "Fondo", "Adornos", "Widgets", "Popup"}
                    : new String[]{"Size", "Styles", "Background", "Decor", "Widgets", "Popup"};
            rail = new FolderTabs(theme, d, titles, this::select);
            scroll = new FolderTabs.Pages(rail);
            sample.setOnTouchListener((view, event) -> sample.rotate(event) || (!compact && scroll.preview(event)));
            page = column();
            page.setPadding(dp(16), dp(6), dp(16), dp(16));
            LinearLayout panel = column();
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, hero);
            lp.setMargins(dp(16), 0, dp(16), dp(6));
            // On wide or short screens scroll the preview with the content.
            (compact ? panel : root).addView(preview, lp);
            panel.addView(page, MATCH, WRAP);
            scroll.addView(panel);
            root.addView(rail, MATCH, WRAP);
            root.addView(scroll, new LinearLayout.LayoutParams(MATCH, 0, 1));
            dialog.setContentView(root);
            dialog.setCanceledOnTouchOutside(true);
            Window window = dialog.getWindow();
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            window.setDimAmount(.42f);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        }

        void show(int first) {
            root.requestFocus();
            dialog.show();
            int screenWidth = c.getResources().getConfiguration().screenWidthDp;
            dialog.getWindow().setLayout(screenWidth > 560 ? dp(560) : MATCH, height);
            dialog.getWindow().getDecorView().getViewTreeObserver().addOnWindowFocusChangeListener(focus -> {
                if (focus && picking && dialog.isShowing()) {
                    picking = false;
                    if (d.editable()) select(WIDGETS);
                    else dialog.dismiss();
                }
            });
            select(d.available(first) ? first : STYLE);
        }

        private void apply() {
            if (d.all) {
                PersonalPopup.confirm(c, str("¿Cambiar los adornos de todas las carpetas?",
                        "Change decorations on all folders?"),
                        str("Se sustituirán los adornos individuales de las demás carpetas.",
                                "This replaces individual decorations on other folders."),
                        str("Aplicar", "Apply"), this::save);
            } else save();
        }

        private void save() {
            Result result = d.apply(name.getText().toString());
            if (result == Result.NO_SPACE) {
                select(SIZE);
                noSpace();
                return;
            }
            if (result == Result.STALE) Toast.makeText(c, str("La carpeta ha cambiado. Vuelve a abrirla.",
                    "The folder changed. Open it again."), Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        }

        private void noSpace() {
            app.lawnchair.gestures.folder.FolderResize.INSTANCE.noSpace(d.launcher);
        }

        private void finishName() {
            if (!name.hasFocus()) return;
            root.requestFocus();
            InputMethodManager keyboard = c.getSystemService(InputMethodManager.class);
            if (keyboard != null) keyboard.hideSoftInputFromWindow(name.getWindowToken(), 0);
        }

        private void select(int selected) {
            int from = tab;
            tab = selected;
            finishName();
            rail.select(tab);
            page.animate().cancel();
            page.setTranslationX(0);
            page.setAlpha(1);
            render();
            scroll.scrollTo(0, 0);
            if (page.isLaidOut() && from != tab && ValueAnimator.areAnimatorsEnabled()) {
                boolean forward = (FolderTabs.position(tab) > FolderTabs.position(from))
                        != (page.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
                page.setTranslationX(dp(forward ? 15 : -15));
                page.setAlpha(.55f);
                page.animate().translationX(0).alpha(1).setDuration(160).start();
            }
        }

        private void render() {
            page.removeAllViews();
            // Keep the name field and tabs in one stable position on every page.
            save.setContentDescription(save.getText() + (d.desktop ? " · " + d.width + " × " + d.height : ""));
            sample.showTab(tab);
            updateBadge();
            switch (tab) {
                case SIZE: size(); break;
                case STYLE: style(); break;
                case POPUP: popup(); break;
                case BACKGROUND: background(); break;
                case DECOR: decorations(); break;
                case WIDGETS: widgets(); break;
            }
        }

        private void updateBadge() {
            String style = d.cover && d.canCover() ? str("Portada", "Cover") : formatName(d.format());
            String size = d.width + " × " + d.height;
            if (tab == POPUP) {
                style = formatName(d.popup);
                size = "Popup";
            }
            boolean fits = badge.getPaint().measureText(style) + dp(18) <= badgeWidth;
            badge.setText(fits ? style + "\n" + size : size);
            badge.setContentDescription(style + ", " + size);
            spin.setVisibility(tab != POPUP && d.format() == FolderPattern.RADIAL ? View.VISIBLE : View.GONE);
        }

        private void size() {
            int mask = 0;
            for (int h = 1; h <= 3; ++h) for (int w = 1; w <= 3; ++w)
                if (d.fits(w, h)) mask |= FolderSizes.bit(w, h);
            FolderSizes sizes = new FolderSizes(mask);
            caption(str("Cuadrícula", "Grid size"), d.width + " × " + d.height);
            LinearLayout axes = column();
            axes.setBackground(theme.box(theme.card, 21));
            axes.setPadding(dp(12), dp(6), dp(10), dp(6));
            page.addView(axes, MATCH, WRAP);
            axis(axes, sizes, true);
            axis(axes, sizes, false);
            if (mask != 511) label(str("Para usar las medidas atenuadas, deja libres las casillas junto a la carpeta o muévela a otra zona.",
                    "For dimmed sizes, clear adjacent cells or move this folder to a free area."), false);
            link(str("Estilo", "Style"), formatName(d.format()), () -> select(STYLE));
            if (!d.supports(d.pattern)) label(str("Se usará Clásica. Se recordará el estilo ",
                    "Classic will be used. Your saved layout is ") + formatName(d.pattern) + ".", false);
            cover();
        }

        private void axis(LinearLayout axes, FolderSizes sizes, boolean width) {
            LinearLayout group = new LinearLayout(c);
            boolean narrow = c.getResources().getConfiguration().fontScale > 1.3f;
            group.setOrientation(narrow ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            group.setGravity(Gravity.CENTER_VERTICAL);
            group.setPadding(0, dp(5), 0, dp(5));
            String title = width ? str("Ancho", "Width") : str("Alto", "Height");
            TextView label = theme.text(title, 15, theme.ink, true);
            label.setGravity(Gravity.CENTER_VERTICAL);
            label.setCompoundDrawablesRelative(theme.symbol(width ? FolderTheme.WIDE : FolderTheme.TALL,
                    accent, 21), null, null, null);
            label.setCompoundDrawablePadding(dp(8));
            if (narrow) label.setPadding(0, 0, 0, dp(7));
            group.addView(label, narrow ? new LinearLayout.LayoutParams(MATCH, WRAP)
                    : new LinearLayout.LayoutParams(0, WRAP, 1));
            LinearLayout track = new LinearLayout(c);
            track.setBackground(theme.box(theme.segment, 16));
            track.setPadding(dp(3), dp(3), dp(3), dp(3));
            for (int i = 1; i <= 3; ++i) {
                final int n = i;
                int other = sizes.companion(width, n, width ? d.height : d.width);
                boolean active = (width ? d.width : d.height) == n;
                Button value = theme.button(Integer.toString(n), () -> {
                    if (other == 0 || active) return;
                    d.width = width ? n : other;
                    d.height = width ? other : n;
                    render();
                });
                value.setContentDescription(title + " " + n + (other != 0 ? ", "
                        + (width ? n : other) + " × " + (width ? other : n) : ""));
                value.setTextSize(16);
                value.setBackground(theme.touch(active ? accent : Color.TRANSPARENT, 13));
                value.setTextColor(active ? theme.onAccent : other == 0 ? theme.muted : theme.ink);
                value.setEnabled(other != 0);
                value.setSelected(active);
                value.setPadding(0, 0, 0, 0);
                track.addView(value, new LinearLayout.LayoutParams(0, WRAP, 1));
            }
            group.addView(track, narrow ? new LinearLayout.LayoutParams(MATCH, WRAP)
                    : new LinearLayout.LayoutParams(0, WRAP, 1.68f));
            axes.addView(group, MATCH, WRAP);
        }

        private void link(String title, String detail, Runnable action) {
            Button button = theme.button(title + (detail.isEmpty() ? "" : "   ·   " + detail), action);
            button.setTextSize(15);
            button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            button.setCompoundDrawablesRelative(null, null, theme.symbol(FolderTheme.NEXT, accent, 20), null);
            button.setBackground(theme.touch(theme.card, 18));
            button.setTextColor(theme.ink);
            button.setPadding(dp(16), dp(15), dp(12), dp(15));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
            lp.topMargin = dp(10);
            page.addView(button, lp);
        }

        private String formatName(int kind) {
            switch (kind) {
                case FolderPattern.ONE_UI: return str("Cuadrícula", "Grid");
                case FolderPattern.RADIAL: return "Radial";
                case FolderPattern.HONEYCOMB: return str("Panal", "Honeycomb");
                case FolderPattern.HEART: return str("Corazón", "Heart");
                case FolderPattern.ARC: return str("Arco", "Arc");
                case FolderPattern.DIAMOND: return str("Diamante", "Diamond");
                case FolderPattern.FEATURE: return str("Protagonista", "Hero");
                case FolderPattern.STACK: return str("Pila", "Stack");
                case FolderPattern.HERO: return str("Destacada", "Featured");
                case FolderPattern.CIRCLE: return str("Círculo", "Circle");
                case FolderPattern.TRIANGLE: return str("Triángulo", "Triangle");
                case FolderPattern.CAPSULE: return str("Cápsula", "Capsule");
                default: return str("Clásica", "Classic");
            }
        }

        private void popup() {
            toggle(str("Abrir junto al icono", "Open near icon"), d.contextual, on -> {
                d.contextual = on;
                render();
            });
            label(d.contextual ? str("Se ajusta al borde de la pantalla.", "Stays within the screen edges.")
                    : str("Se abre en el centro de la pantalla.", "Opens in the center of the screen."), false);
            label(str("Animación de entrada", "Entrance animation"), true);
            options(es ? new String[]{"Desde icono", "Fundido", "Elevar"}
                       : new String[]{"From icon", "Fade", "Rise"}, d.entrance, 3,
                    value -> { d.entrance = value; render(); });
            label(str("Forma del popup", "Popup shape"), true);
            label(str("No cambia el tamaño de la carpeta. Toca el nombre en el popup para organizar apps y widgets.",
                    "Keeps the folder size. Tap the popup title to manage apps and widgets."), false);
            layouts(d.popup, FolderLook.apps(d.info), 511, true);
        }

        private void style() {
            link(str("Popup de carpeta", "Folder popup"), formatName(d.popup), () -> select(POPUP));
            if (!d.desktop) {
                label(str("Carpeta del dock", "Dock folder"), true);
                cover();
                return;
            }
            int active = d.format(), count = FolderLook.apps(d.info);
            if ((d.width > 1 || d.height > 1) && active != FolderPattern.RADIAL) {
                toggle(str("Desplazamiento vertical continuo", "Continuous vertical scrolling"),
                        d.continuous, on -> { d.continuous = on; render(); });
                label(d.continuous ? str("Desliza hacia arriba para ver más apps.", "Swipe up for more apps.")
                        : str("Desliza a los lados para cambiar de página.", "Swipe sideways to change pages."), false);
            }
            String size = d.width + " × " + d.height;
            LinearLayout heading = row();
            heading.addView(theme.text(str("Forma de la carpeta", "Folder layout"), 16, theme.ink, true),
                    new LinearLayout.LayoutParams(0, WRAP, 1f));
            Button resize = theme.button(size, () -> select(SIZE));
            resize.setContentDescription(str("Cambiar tamaño", "Change size") + ", " + size);
            resize.setCompoundDrawablesRelative(null, null, theme.symbol(FolderTheme.NEXT, accent, 17), null);
            resize.setTextColor(accent);
            resize.setBackground(new InsetDrawable(theme.touch(theme.selected, 19), 0, dp(6), 0, dp(6)));
            resize.setPadding(dp(12), 0, dp(7), 0);
            heading.addView(resize);
            int mask = 0;
            for (int h = 1; h <= 3; ++h) for (int w = 1; w <= 3; ++w)
                if (d.fits(w,h)) mask |= FolderSizes.bit(w,h);

            layouts(active, count, mask, false);
            if (!d.supports(d.pattern)) label(str("Tu estilo guardado es ", "Your saved layout is ")
                    + formatName(d.pattern) + str(". Se recuperará cuando vuelva a ser compatible.",
                    ". It will return when the folder supports it again."), false);
            if (count < 0) {
                label(str("Algunos elementos de esta carpeta no admiten acceso directo.",
                        "Some items in this folder don’t support direct launch."), false);
            } else if (active == FolderPattern.CLASSIC) {
                label(str("La medida bajo cada estilo indica el tamaño que se usará al elegirlo.",
                        "The dimensions under a layout show the size it will use."), false);
            } else if (active == FolderPattern.RADIAL) {
                label(str("Arrastra los iconos para girar. En el escritorio, toca el centro para abrir la carpeta.",
                        "Drag the icons to rotate. On your home screen, tap the center to open the folder."), false);
            } else {
                label(str("Toca una app para abrirla o el fondo para ver toda la carpeta.",
                        "Tap an app to launch it, or the background to open the whole folder."), false);
            }
        }

        private void layouts(int active, int count, int mask, boolean popup) {
            float scale = c.getResources().getConfiguration().fontScale;
            int screen = c.getResources().getConfiguration().screenWidthDp;
            int columns = screen < 340 || scale > 1.18f ? 2 : 3;
            int length = FolderPattern.CHOICES.length;
            for (int index = 0; index < length; index += columns) {
                LinearLayout line = row();
                line.setBaselineAligned(false);
                for (int column = 0; column < columns; ++column) {
                    int position = index + column;
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH, 1);
                    lp.setMargins(dp(4), dp(4), dp(4), dp(4));
                    if (position < length) {
                        int kind = popup && position == 0 ? FolderPattern.CLASSIC
                                : FolderPattern.CHOICES[popup ? position - 1 : position];
                        FolderFit fit = popup
                                ? new FolderFit(kind, FolderPresentation.width(kind), FolderPresentation.height(kind),
                                        count < 0 && kind != FolderPattern.CLASSIC ? 0 : count, mask)
                                : new FolderFit(kind, d.width, d.height, count, mask);
                        line.addView(tile(kind, fit, count, active == kind), lp);
                    } else {
                        line.addView(new View(c), lp);
                    }
                }
            }
        }

        private FrameLayout tile(int kind, FolderFit fit, int apps, boolean selected) {
            FrameLayout frame = new FrameLayout(c);
            String title = formatName(kind);
            String reason = null;
            if (!fit.compatible) {
                if (apps < 0) reason = str("No compatible", "Unavailable");
                else reason = (FolderPattern.trio(kind) ? "3" : "2") + " apps";
            } else if (!fit.fits) reason = str("Sin espacio", "No space");
            String extra = reason == null ? fit.label() : reason;
            if (tab == POPUP && reason == null) {
                extra = kind == FolderPattern.CLASSIC ? str("Original", "Original")
                        : FolderPattern.capacity(kind, fit.width, fit.height) + str(" por pág.", " per page");
            }
            TextView card = theme.text(title, 13, selected ? accent : theme.ink, true);
            card.setGravity(Gravity.CENTER);
            card.setPadding(dp(3), dp(8), dp(3), dp(7));
            card.setCompoundDrawablePadding(dp(3));
            FolderFit previewSize = fit.compatible ? fit : new FolderFit(kind, 2, 2, 9, 511);
            int shape = kind == FolderPattern.CLASSIC ? FolderArt.CLASSIC : FolderArt.expandedShape(kind);
            card.setCompoundDrawables(null, new OrnamentSwatch(shape, accent, Ornament.NONE,
                    previewSize.width, previewSize.height, dp(66)), null, null);
            // The compound drawable and detail share a single ripple and accessibility node.
            LinearLayout contents = column();
            contents.setGravity(Gravity.CENTER);
            contents.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            contents.addView(card, MATCH, WRAP);
            TextView note = theme.text(extra, 12, selected ? accent : theme.quiet, false);
            note.setGravity(Gravity.CENTER);
            note.setPadding(dp(3), 0, dp(3), dp(8));
            contents.addView(note, MATCH, WRAP);
            if (!fit.fits) card.setAlpha(.58f);
            frame.setBackground(selection(selected, 18));
            frame.setSelected(selected);
            frame.setAccessibilityDelegate(new View.AccessibilityDelegate() {
                @Override public void onInitializeAccessibilityNodeInfo(View host,
                        android.view.accessibility.AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.setClassName(android.widget.RadioButton.class.getName());
                    info.setCheckable(true);
                    info.setChecked(selected);
                }
            });
            frame.setFocusable(true);
            frame.setContentDescription(title + ", " + extra);
            frame.setOnClickListener(v -> choose(kind, fit, apps));
            frame.addView(contents, MATCH, MATCH);
            if (selected) {
                ImageView check = new ImageView(c);
                check.setImageDrawable(theme.symbol(FolderTheme.CHECK, theme.onAccent, 15));
                check.setBackground(theme.box(accent, 12));
                check.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(20), dp(20),
                        Gravity.TOP | Gravity.END);
                lp.topMargin = dp(6);
                lp.setMarginEnd(dp(6));
                frame.addView(check, lp);
            }
            return frame;
        }

        private void choose(int kind, FolderFit fit, int apps) {
            if (!fit.compatible) {
                String hint = apps < 0 ? str("Reúne apps o subcarpetas para usar este diseño.",
                        "Use apps or subfolders for this layout.")
                        : FolderPattern.trio(kind) ? str("Añade al menos tres apps.", "Add at least three apps.")
                        : str("Añade al menos dos apps.", "Add at least two apps.");
                Toast.makeText(c, hint, Toast.LENGTH_LONG).show();
                return;
            }
            if (tab == POPUP) {
                d.popup = kind;
                render();
                return;
            }
            if (!fit.fits || !d.fits(fit.width, fit.height)) {
                PersonalPopup.confirm(c, str("Falta espacio para ", "Not enough space for ") + formatName(kind),
                        str("Deja libre un área de ", "Clear an area of ") + fit.label()
                                + str(" o mueve la carpeta a otro lugar.", " or move the folder to a free spot."),
                        str("Ver tamaños", "View sizes"), () -> select(SIZE));
                return;
            }
            d.width = fit.width;
            d.height = fit.height;
            d.pattern = kind;
            render();
            if (compact) scroll.smoothScrollTo(0, 0);
        }

        private void background() {
            label(str("Fondo de todas las carpetas", "Background for all folders"), true);
            String[] modes = es ? new String[]{"Original", "Tinte", "Desenfoque"}
                    : new String[]{"Default", "Tint", "Blur"};
            options(modes, d.mode, 3, mode -> { d.mode = mode; render(); });
            if (d.mode != 0) slider(str("Opacidad", "Opacity"), d.opacity, 0, 100, v -> d.opacity = v);
            if (d.mode == 2) {
                slider(str("Desenfoque", "Blur strength"), d.blur, 1, 50, v -> d.blur = v);
                label(str("La muestra usa una imagen fija. Si Android no comparte el fondo, se conserva el tinte.",
                        "The preview uses a still image. If Android hides your wallpaper, the tint remains."), false);
            }
        }

        private void cover() {
            Switch cover = toggle(str("Primera app como portada", "First app as cover"), d.cover, on -> {
                d.cover = on;
                sample.showTab(tab);
                updateBadge();
            });
            cover.setEnabled(d.canCover());
            cover.setAlpha(d.canCover() ? 1 : .65f);
            label(d.canCover() ? str("Toca para abrir la primera app. Desliza hacia arriba para abrir la carpeta.",
                    "Tap to launch the first app. Swipe up to open the folder.")
                    : str("La portada necesita una carpeta 1 × 1 con una app en primer lugar.",
                    "Cover requires a 1 × 1 folder with an app in first position."), false);
        }

        private void decorations() {
            String[] types = es ? new String[]{"Halo", "Marco", "Ondas", "Estrellas", "Flores", "Geometría"}
                    : new String[]{"Halo", "Frame", "Waves", "Stars", "Flowers", "Geometry"};
            int shape = sample.shape();
            LinearLayout line = null;
            for (int i = 0; i < TYPES.length; ++i) {
                if (i % 3 == 0) line = row();
                Ornament type = TYPES[i];
                Button card = choice(types[i], type == d.ornament, () -> {
                    d.ornament = type;
                    render();
                });
                card.setTextSize(13);
                card.setPadding(dp(2), dp(4), dp(2), dp(5));
                swatches[i] = new OrnamentSwatch(shape, d.color == 0 ? sample.color() : d.color,
                        type, d.width, d.height, dp(44));
                card.setCompoundDrawables(null, swatches[i], null, null);
                cell(line, card);
            }
            page.addView(choice(str("Sin adorno", "None"), d.ornament == Ornament.NONE,
                    () -> { d.ornament = Ornament.NONE; render(); }), MATCH, WRAP);
            if (d.ornament != Ornament.NONE) {
                slider(str("Intensidad", "Intensity"), d.intensity, 0, 100, v -> d.intensity = v);
                slider(str("Separación", "Spacing"), d.spacing, 0, 100, v -> d.spacing = v);
                toggle(str("Animar adorno", "Animate decoration"), d.animate, on -> {
                    d.animate = on;
                    sample.showTab(tab);
                });
                label(str("Color", "Color"), true);
                options(es ? new String[]{"Automático", "Personalizado"} : new String[]{"Auto", "Custom"},
                        d.color == 0 ? 0 : 1, 2, i -> {
                            d.color = i == 0 ? 0 : Color.HSVToColor(hsv);
                            render();
                        });
                if (d.color != 0) {
                    slider(str("Tono", "Hue"), Math.round(hsv[0]), 0, 359, v -> tone(0, v));
                    slider(str("Saturación", "Saturation"), Math.round(hsv[1] * 100), 0, 100, v -> tone(1, v / 100f));
                    slider(str("Brillo", "Brightness"), Math.round(hsv[2] * 100), 0, 100, v -> tone(2, v / 100f));
                }
                page.addView(choice(str("Repetir vista previa", "Replay preview"), false,
                        () -> { scroll.smoothScrollTo(0, 0); sample.showTab(tab); }), MATCH, WRAP);
            }
            toggle(str("Aplicar adorno a todas las carpetas", "Apply decoration to all folders"),
                    d.all, on -> d.all = on);
        }

        private void tone(int index, float value) {
            hsv[index] = value;
            d.color = Color.HSVToColor(hsv);
            for (OrnamentSwatch swatch : swatches) swatch.setPreviewColor(d.color);
        }

        private void widgets() {
            DockWidgets widgets = DockWidgets.INSTANCE;
            SharedPreferences prefs = widgets.prefs(d.launcher);
            String current = FolderShelf.current(d.launcher, d.id);
            label(str("Widgets de esta carpeta", "Widgets in this folder"), true);
            String empty = null;
            for (int i = 0; i < 4; i++) {
                String key = FolderShelf.widgetKey(d.id, i);
                if (prefs.getInt(key, 0) <= 0) {
                    if (empty == null) empty = key;
                    continue;
                }
                CharSequence provider = widgets.labelForProvider(d.launcher, widgets.info(d.launcher, key));
                String text = provider == null ? str("Widget no disponible", "Unavailable widget") : provider.toString();
                page.addView(choice((i + 1) + "   " + text, key.equals(current), () -> pick(key)), MATCH, WRAP);
            }
            if (empty != null) {
                String slot = empty;
                page.addView(choice(str("+  Añadir widget", "+  Add widget"), false, () -> pick(slot)), MATCH, WRAP);
            }
            label(str("Toca un widget para cambiarlo o quitarlo. El selector guarda estos cambios por separado. Puedes añadir hasta cuatro.",
                    "Tap a widget to replace or remove it. The picker saves these changes separately. You can add up to four."), false);
        }

        private void pick(String key) {
            if (!d.editable() || !d.available(WIDGETS)) return;
            picking = true;
            DockWidgetPickerActivity.Companion.open$lawnchair(d.launcher, key, null);
        }

        private void options(String[] names, int selected, int columns, IntConsumer select) {
            LinearLayout row = null;
            for (int i = 0; i < names.length; i++) {
                if (i % columns == 0) row = row();
                final int index = i;
                cell(row, choice(names[i], i == selected, () -> select.accept(index)));
            }
        }

        private TextView caption(String title, String value) {
            LinearLayout line = row();
            line.setPadding(dp(3), dp(10), dp(3), dp(9));
            line.addView(theme.text(title, 16, theme.ink, true), new LinearLayout.LayoutParams(0, WRAP, 1));
            TextView current = theme.text(value, 15, accent, true);
            line.addView(current);
            return current;
        }

        private void slider(String text, int value, int min, int max, IntConsumer changed) {
            String suffix = max == 100 ? "%" : max == 359 ? "°" : "";
            TextView caption = caption(text, value + suffix);
            SeekBar bar = new SeekBar(c);
            bar.setContentDescription(text);
            bar.setMin(min);
            bar.setMax(max);
            bar.setProgress(value);
            bar.setThumbTintList(android.content.res.ColorStateList.valueOf(accent));
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
            bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(theme.line));
            bar.setMinimumHeight(dp(48));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar bar, int v, boolean user) {
                    if (!user) return;
                    changed.accept(v);
                    caption.setText(v + suffix);
                    sample.showTab(tab);
                }
                @Override public void onStartTrackingTouch(SeekBar bar) {}
                @Override public void onStopTrackingTouch(SeekBar bar) {}
            });
            page.addView(bar, MATCH, WRAP);
        }

        private Switch toggle(String text, boolean state, java.util.function.Consumer<Boolean> listener) {
            Switch toggle = new Switch(c);
            toggle.setText(text);
            toggle.setTextSize(15);
            toggle.setTypeface(theme.medium);
            toggle.setTextColor(theme.ink);
            toggle.setMinHeight(dp(58));
            toggle.setBackground(theme.touch(theme.card, 18));
            toggle.setPadding(dp(16), dp(10), dp(14), dp(10));
            toggle.setSwitchPadding(dp(12));
            toggle.setThumbTintList(theme.state(accent, theme.muted));
            toggle.setTrackTintList(theme.state(theme.selected, theme.line));
            toggle.setChecked(state);
            toggle.setOnCheckedChangeListener((v, checked) -> listener.accept(checked));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
            lp.topMargin = dp(8);
            page.addView(toggle, lp);
            return toggle;
        }

        private TextView label(String title, boolean heading) {
            TextView v = theme.text(title, heading ? 16 : 14, heading ? theme.ink : theme.quiet, heading);
            v.setPadding(dp(4), dp(heading ? 13 : 8), dp(4), dp(8));
            v.setLineSpacing(dp(2), 1);
            page.addView(v, MATCH, WRAP);
            return v;
        }

        private android.graphics.drawable.RippleDrawable selection(boolean selected, int radius) {
            GradientDrawable pill = theme.box(selected ? theme.selected : theme.card, radius);
            if (selected) pill.setStroke(Math.max(1, dp(2)), accent);
            return new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(theme.ripple), pill, null);
        }

        private Button choice(String text, boolean selected, Runnable listener) {
            Button b = theme.button(text, listener);
            b.setSelected(selected);
            b.setBackground(selection(selected, 16));
            b.setTextColor(selected ? accent : theme.ink);
            b.setPadding(dp(7), dp(9), dp(7), dp(9));
            return b;
        }

        private void cell(LinearLayout parent, Button button) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP, 1f);
            lp.setMargins(dp(3), dp(4), dp(3), dp(4));
            parent.addView(button, lp);
        }

        private LinearLayout row() {
            LinearLayout row = new LinearLayout(c);
            row.setGravity(Gravity.CENTER_VERTICAL);
            page.addView(row, MATCH, WRAP);
            return row;
        }

        private LinearLayout column() {
            LinearLayout column = new LinearLayout(c);
            column.setOrientation(LinearLayout.VERTICAL);
            return column;
        }

        private String str(String spanish, String english) { return es ? spanish : english; }
        private int dp(float value) { return theme.dp(value); }
    }
}
