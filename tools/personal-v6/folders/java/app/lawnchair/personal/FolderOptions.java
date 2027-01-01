package app.lawnchair.personal;

import static app.lawnchair.personal.FolderSession.*;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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
        this(launcher, icon, SIZE);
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
        private final AlertDialog dialog;
        private final Button[] tabs = new Button[5];
        private final String[] titles;
        private final HorizontalScrollView rail;
        private final ScrollView scroll;
        private final LinearLayout root, panel, page;
        private final int bodyHeight;
        private final ColorStateList textColors;
        private final EditText name;
        private final FolderSample sample;
        private final OrnamentSwatch[] swatches = new OrnamentSwatch[TYPES.length];
        private final float[] hsv = new float[3];
        private int tab;
        private boolean picking;

        Editor(FolderSession draft) {
            d = draft;
            AlertDialog.Builder builder = new AlertDialog.Builder(d.launcher);
            c = builder.getContext();
            es = spanish(c);
            titles = es ? new String[]{"Tamaño", "Estilo", "Apertura", "Adornos", "Widgets"}
                    : new String[]{"Size", "Style", "Opening", "Decor", "Widgets"};
            TypedValue color = new TypedValue();
            accent = c.getTheme().resolveAttribute(android.R.attr.colorAccent, color, true)
                    ? color.data : 0xff778cee;
            Color.colorToHSV(d.color == 0 ? accent : d.color, hsv);
            textColors = new TextView(c).getTextColors();
            root = column();
            root.setPadding(dp(16), dp(12), dp(16), 0);
            root.setFocusableInTouchMode(true);
            name = new EditText(c);
            name.setSingleLine(true);
            name.setTextSize(21);
            name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            name.setHint(str("Nombre de la carpeta", "Folder name"));
            name.setContentDescription(name.getHint());
            name.setText(d.initialName);
            name.setMinHeight(dp(48));
            root.addView(name, MATCH, WRAP);

            rail = new HorizontalScrollView(c);
            rail.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(c);
            for (int i = 0; i < tabs.length; i++) {
                if (!d.available(i)) continue;
                final int index = i;
                Button button = choice(titles[i], false, () -> select(index));
                tabs[i] = button;
                row.addView(button);
            }
            rail.addView(row);
            root.addView(rail, MATCH, WRAP);
            scroll = new ScrollView(c);
            panel = column();
            sample = new FolderSample(c, d, accent);
            panel.addView(sample, MATCH, dp(150));
            page = column();
            panel.addView(page, MATCH, WRAP);
            scroll.addView(panel);
            int height = c.getResources().getConfiguration().screenHeightDp;
            bodyHeight = dp(Math.min(452, Math.max(110, height - 282)));
            root.addView(scroll, new LinearLayout.LayoutParams(MATCH, bodyHeight, 1));
            dialog = builder.setView(root).setPositiveButton(str("Aplicar", "Apply"), null)
                    .setNegativeButton(android.R.string.cancel, null).create();
            dialog.setTitle(title(c));
        }

        void show(int first) {
            dialog.show();
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> apply());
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
                new AlertDialog.Builder(c).setTitle(str("¿Cambiar los adornos de todas las carpetas?",
                        "Change decorations on all folders?"))
                        .setMessage(str("Se sustituirán los adornos individuales de las demás carpetas.",
                                "This replaces individual decorations on other folders."))
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(str("Aplicar", "Apply"), (box, which) -> save()).show();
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

        private void select(int selected) {
            tab = selected;
            // Keep the sample on screen while tuning sliders. In landscape
            // all content shares one scroll area to leave room for controls.
            boolean pin = (tab == DECOR || tab == STYLE && d.desktop) && bodyHeight >= dp(318);
            LinearLayout owner = pin ? root : panel;
            if (sample.getParent() != owner) {
                ((ViewGroup) sample.getParent()).removeView(sample);
                int sampleHeight = pin ? dp(122) : dp(150);
                owner.addView(sample, pin ? 2 : 0, new LinearLayout.LayoutParams(MATCH, sampleHeight));
                scroll.setLayoutParams(new LinearLayout.LayoutParams(MATCH,
                        bodyHeight - (pin ? sampleHeight : 0), 1));
            }
            if (name.hasFocus()) {
                name.clearFocus();
                InputMethodManager keyboard = c.getSystemService(InputMethodManager.class);
                if (keyboard != null) keyboard.hideSoftInputFromWindow(name.getWindowToken(), 0);
            }
            for (int i = 0; i < tabs.length; i++) if (tabs[i] != null) mark(tabs[i], i == tab);
            rail.post(() -> {
                Button button = tabs[tab];
                rail.smoothScrollTo(button.getLeft() - (rail.getWidth() - button.getWidth()) / 2, 0);
            });
            render();
            scroll.scrollTo(0, 0);
        }

        private void render() {
            page.removeAllViews();
            sample.setVisibility(tab == WIDGETS ? View.GONE : View.VISIBLE);
            sample.showTab(tab);
            switch (tab) {
                case SIZE: size(); break;
                case STYLE: style(); break;
                case OPEN: opening(); break;
                case DECOR: decorations(); break;
                case WIDGETS: widgets(); break;
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText(d.desktop
                    ? str("Aplicar", "Apply") + " · " + d.width + " × " + d.height : str("Aplicar", "Apply"));
        }

        private void size() {
            label(str("Ancho × alto", "Width × height"), true);
            for (int h = 1; h <= 3; h++) {
                LinearLayout row = row();
                for (int w = 1; w <= 3; w++) {
                    final int x = w, y = h;
                    Button size = choice(w + " × " + h, d.width == w && d.height == h, () -> {
                        d.width = x;
                        d.height = y;
                        render();
                    });
                    if (!d.fits(w, h)) {
                        size.setEnabled(false);
                        size.setAlpha(.38f);
                    }
                    cell(row, size);
                }
            }
            page.addView(choice(str("Elegir forma · ", "Choose layout · ") + formatName(d.format()),
                    false, () -> select(STYLE)), MATCH, WRAP);
            label(str("Los tamaños atenuados no caben. Para arrastrar los bordes, mantén pulsada la carpeta y elige Cambiar tamaño.",
                    "Dimmed sizes won't fit. To drag the edges, hold the folder and choose Resize."), false);
        }

        private String formatName(int kind) {
            switch (kind) {
                case FolderPattern.ONE_UI: return "One UI";
                case FolderPattern.HERO: return str("Destacada", "Featured");
                case FolderPattern.CIRCLE: return str("Círculo", "Circle");
                case FolderPattern.TRIANGLE: return str("Triángulo", "Triangle");
                case FolderPattern.CAPSULE: return str("Cápsula", "Capsule");
                default: return str("Clásica", "Classic");
            }
        }

        private void patterns() {
            int active = d.format();
            int count = FolderLook.apps(d.info);
            String size = d.width + " × " + d.height;
            label(str("Forma de esta carpeta · ", "Folder layout · ") + size, true);
            LinearLayout row = null;
            int options = 0;
            for (int kind : FolderPattern.CHOICES) {
                if (!d.supports(kind)) continue;
                if (options++ % 2 == 0) row = row();
                Button card = choice(formatName(kind), active == kind, () -> {
                    d.pattern = kind;
                    render();
                });
                int shape = kind == FolderPattern.CLASSIC && d.width == 1 && d.height == 1
                        ? sample.shape() : FolderArt.expandedShape(kind);
                card.setCompoundDrawables(null, new OrnamentSwatch(shape, accent, Ornament.NONE,
                        d.width, d.height, dp(54)), null, null);
                cell(row, card);
            }
            if (!d.supports(d.pattern)) {
                label(str("Se usará Clásica hasta que puedas volver a usar ",
                        "Classic is used until you can switch back to ") + formatName(d.pattern), false);
            }
            if (count < 0) {
                label(str("Las formas nuevas requieren una carpeta que solo contenga apps.",
                        "The new layouts require a folder containing only apps."), false);
            } else if (active == FolderPattern.CLASSIC) {
                if (d.width == 1 && d.height == 1) {
                    label(str("Elige 2 × 2 para ver más formas o amplía una sola fila o columna para usar Cápsula.",
                            "Choose 2 × 2 for more layouts or expand one row or column to use Capsule."), false);
                } else if (!d.supports(FolderPattern.TRIANGLE)) {
                    label(str("Círculo y Triángulo necesitan 2 × 2 o 3 × 3 y al menos tres apps.",
                            "Circle and Triangle require 2 × 2 or 3 × 3 and at least three apps."), false);
                }
            } else if (active == FolderPattern.ONE_UI) {
                label(str("Toca un icono para abrir la app o las miniaturas para abrir la carpeta.",
                        "Tap an icon to launch its app or the thumbnails for the whole folder."), false);
            } else {
                if (FolderPattern.trio(active)) {
                    label(str("Toca una app para abrirla o el punto central para abrir la carpeta.",
                            "Tap an app to launch it or the center dot to open the folder."), false);
                } else if (active == FolderPattern.HERO) {
                    label(str("La primera app de cada página ocupa más espacio. Reordena las apps en la carpeta para elegirla.",
                            "The first app on each page is larger. Reorder apps inside the folder to choose it."), false);
                }
                LargeFolderGrid grid = new LargeFolderGrid(active, d.width, d.height, count, 0);
                if (grid.pageCount() > 1) label(str("Desliza sobre la carpeta para cambiar de página.",
                        "Swipe on the folder to turn the page.") + "  ·  " + grid.pageCount(), false);
            }
            page.addView(choice(str("Cambiar tamaño", "Resize"), false, () -> select(SIZE)), MATCH, WRAP);
        }

        private void style() {
            if (d.desktop) patterns();
            label(str("Fondo de todas las carpetas", "Background for all folders"), true);
            String[] modes = es ? new String[]{"Original", "Tinte", "Desenfoque"}
                    : new String[]{"Default", "Tint", "Blur"};
            options(modes, d.mode, 3, mode -> { d.mode = mode; render(); });
            if (d.mode != 0) slider(str("Opacidad", "Opacity"), d.opacity, 0, 100, v -> d.opacity = v);
            if (d.mode == 2) {
                slider(str("Desenfoque", "Blur strength"), d.blur, 1, 50, v -> d.blur = v);
                label(str("Si Android no permite leer el fondo, se usa el tinte. La muestra solo representa el color.",
                        "If Android blocks wallpaper access, the tint is used. The preview shows the tint only."), false);
            }
        }

        private void opening() {
            if (d.desktop) {
                toggle(str("Apertura circular", "Circular opening"), d.circular, on -> {
                    d.circular = on;
                    sample.showTab(tab);
                });
                label(str("Gira para recorrer las apps y toca la rueda para frenarla. El centro abre la carpeta completa con sus widgets.",
                        "Spin to browse apps and tap the wheel to stop it. The center opens the full folder with its widgets."), false);
            }
            Switch cover = toggle(str("Primera app como portada", "First app as cover"), d.cover, on -> {
                d.cover = on;
                sample.showTab(tab);
            });
            cover.setEnabled(d.canCover());
            label(d.canCover() ? str("Toca para abrir la primera app. Desliza hacia arriba para abrir la carpeta.",
                    "Tap to launch the first app. Swipe up to open the folder.")
                    : str("La portada necesita una carpeta 1 × 1 con una app en primer lugar.",
                    "Cover requires a 1 × 1 folder with an app in first position."), false);
        }

        private void decorations() {
            String[] types = es ? new String[]{"Halo", "Marco", "Ondas", "Estrellas", "Flores", "Geometría"}
                    : new String[]{"Halo", "Frame", "Waves", "Stars", "Flowers", "Geometry"};
            if (d.desktop && d.circular) {
                label(str("Vista previa del mismo adorno", "Preview the same decoration"), true);
                options(es ? new String[]{"Carpeta", "Rueda"} : new String[]{"Folder", "Wheel"},
                        sample.showWheel ? 1 : 0, 2, i -> { sample.showWheel = i == 1; render(); });
            }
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
            int pick = recommended(shape & 15);
            LinearLayout actions = row();
            cell(actions, choice(str("Sin adorno", "None"), d.ornament == Ornament.NONE,
                    () -> { d.ornament = Ornament.NONE; render(); }));
            Button suggestion = choice(str("Sugerido · ", "Try ") + types[pick], false, () -> {
                d.ornament = TYPES[pick];
                boolean dock = !d.desktop;
                d.intensity = dock ? 67 : 88;
                d.spacing = dock ? 22 : shape == FolderArt.WHEEL ? 42 : d.large() ? 32 : 47;
                render();
            });
            cell(actions, suggestion);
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

        private static int recommended(int shape) {
            switch (shape) {
                case FolderArt.COVER: return 0;       // halo
                case FolderArt.TRIANGLE: return 3;
                case FolderArt.CIRCLE: return 2;
                case FolderArt.CAPSULE: return 0;
                case FolderArt.HERO:
                case FolderArt.EXPANDED: return 1;    // frame
                case FolderArt.WHEEL: return 2;       // waves
                case FolderArt.ONE_UI: return 3;      // stars
                case FolderArt.DOCK: return 5;        // geometry
                case FolderArt.DOCK_COVER: return 0;
                default: return 4;                    // flowers
            }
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

        private void slider(String text, int value, int min, int max, IntConsumer changed) {
            TextView caption = label(text + "   " + value, true);
            SeekBar bar = new SeekBar(c);
            bar.setContentDescription(text);
            bar.setMin(min);
            bar.setMax(max);
            bar.setProgress(value);
            bar.setMinimumHeight(dp(48));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar bar, int v, boolean user) {
                    if (!user) return;
                    changed.accept(v);
                    caption.setText(text + "   " + v);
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
            toggle.setTextSize(16);
            toggle.setMinHeight(dp(56));
            toggle.setSwitchPadding(dp(14));
            toggle.setChecked(state);
            toggle.setOnCheckedChangeListener((v, checked) -> listener.accept(checked));
            page.addView(toggle, MATCH, WRAP);
            return toggle;
        }

        private TextView label(String title, boolean heading) {
            TextView v = new TextView(c);
            v.setText(title);
            v.setTextSize(heading ? 16 : 14);
            v.setTypeface(Typeface.DEFAULT, heading ? Typeface.BOLD : Typeface.NORMAL);
            v.setPadding(dp(5), dp(heading ? 12 : 5), dp(5), dp(8));
            if (!heading) v.setAlpha(.82f);
            page.addView(v, MATCH, WRAP);
            return v;
        }

        private Button choice(String text, boolean selected, Runnable listener) {
            Button b = new Button(c, null, android.R.attr.borderlessButtonStyle);
            b.setText(text);
            b.setTextSize(14);
            b.setAllCaps(false);
            b.setGravity(Gravity.CENTER);
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setMinHeight(dp(48));
            b.setPadding(dp(9), dp(6), dp(9), dp(6));
            b.setOnClickListener(v -> listener.run());
            mark(b, selected);
            return b;
        }

        private void mark(Button b, boolean selected) {
            GradientDrawable pill = new GradientDrawable();
            pill.setCornerRadius(dp(15));
            pill.setColor((selected ? 0x37000000 : 0x0c000000) | (accent & 0xffffff));
            if (selected) pill.setStroke(Math.max(1, dp(1)), accent);
            b.setSelected(selected);
            b.setTypeface(Typeface.DEFAULT, selected ? Typeface.BOLD : Typeface.NORMAL);
            b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33000000 | (accent & 0xffffff)), pill, null));
            b.setTextColor(textColors);
        }

        private void cell(LinearLayout parent, Button button) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP, 1f);
            lp.setMargins(dp(2), dp(2), dp(2), dp(2));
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
        private int dp(int value) { return Math.round(c.getResources().getDisplayMetrics().density * value); }
    }
}
