package app.lawnchair.personal;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import app.lawnchair.studio.Art;
import app.lawnchair.studio.Design;
import app.lawnchair.studio.Scene;
import app.lawnchair.studio.StudioCanvasKt;
import app.lawnchair.studio.StudioPreview;
import app.lawnchair.studio.StudioStore;
import kotlin.Unit;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.functions.Function1;

/** Library content only. StudioActivity owns the draft, viewport and document picker. */
public final class StudioLibrary extends LinearLayout {
    private static final int MATCH = LayoutParams.MATCH_PARENT, WRAP = LayoutParams.WRAP_CONTENT;
    private static final int SAVE = 0, DOWNLOAD = 1, SHARE = 2, IMPORT = 3, MORE = 4;
    private static final int PAGE = 6, NAME_LIMIT = 48, CODE_LIMIT = 160;
    private static final StudioStore STORE = StudioStore.INSTANCE;

    private final FolderTheme theme;
    private final boolean es;
    private final Button export;
    private final TextView exportNote;
    private final LinearLayout saved;
    private Scene scene;
    private Design design;
    private Bitmap photo;
    private Function0<Unit> onExport;
    private Function1<Design, Unit> onLoad;
    private int limit = PAGE;
    private Dialog dialog;

    public static Function1<Context, View> factory() { return StudioLibrary::new; }

    public static Function1<View, Unit> bind(Scene scene, Design draft, Bitmap photo, boolean writing,
                                            boolean canExport, Function0<Unit> onExport,
                                            Function1<Design, Unit> onLoad) {
        return view -> {
            StudioLibrary tab = (StudioLibrary) view;
            boolean refresh = !scene.equals(tab.scene) || photo != tab.photo;
            tab.scene = scene;
            tab.design = draft;
            tab.photo = photo;
            tab.onExport = onExport;
            tab.onLoad = onLoad;
            tab.export.setEnabled(!writing && canExport);
            tab.export.setText(writing ? tab.t("Exportando…", "Exporting…") : tab.t("Exportar PNG", "Export PNG"));
            tab.exportNote.setText(canExport || writing
                    ? tab.t("Imagen fija con el fondo y los adornos, sin iconos, carpetas ni widgets.",
                            "A still image of the background and decorations, without icons, folders or widgets.")
                    : tab.t("Falta la foto de fondo. Usa un degradado para exportar.",
                            "The background photo is unavailable. Use a gradient to export."));
            if (refresh) tab.refresh();
            return Unit.INSTANCE;
        };
    }

    private StudioLibrary(Context context) {
        super(context);
        theme = new FolderTheme(context);
        es = "es".equals(context.getResources().getConfiguration().getLocales().get(0).getLanguage());
        setOrientation(VERTICAL);
        LinearLayout actions = card();
        actions.addView(action(t("Guardar estilo", "Save style"), SAVE, () -> prompt(false)));
        export = action("", DOWNLOAD, () -> { if (onExport != null) onExport.invoke(); });
        actions.addView(export, gap(8));
        exportNote = note("");
        actions.addView(exportNote, gap(8));

        saved = card();
        LinearLayout codes = card();
        codes.addView(heading(t("Códigos de estilo", "Style codes")));
        codes.addView(note(t("El código solo incluye los ajustes del estilo. Tu foto, apps y adornos quedan fuera.",
                "Only style settings are shared. Your photo, apps and decorations stay private.")), gap(6));
        codes.addView(action(t("Compartir código", "Share code"), SHARE, this::share), gap(10));
        codes.addView(action(t("Importar código", "Import code"), IMPORT, () -> prompt(true)), gap(6));
    }

    private String t(String spanish, String english) { return es ? spanish : english; }
    private int dp(int size) { return theme.dp(size); }

    private LayoutParams gap(int top) {
        LayoutParams params = new LayoutParams(MATCH, WRAP);
        params.topMargin = dp(top);
        return params;
    }

    private LinearLayout card() {
        LinearLayout group = new LinearLayout(getContext());
        group.setOrientation(VERTICAL);
        group.setPadding(dp(16), dp(16), dp(16), dp(16));
        group.setBackground(theme.box(theme.card, 22));
        addView(group, gap(getChildCount() == 0 ? 0 : 12));
        return group;
    }

    private TextView heading(String text) {
        TextView title = theme.text(text, 18, theme.ink, true);
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        return title;
    }

    private TextView note(String text) {
        TextView label = theme.text(text, 14, theme.quiet, false);
        label.setLineSpacing(dp(2), 1);
        return label;
    }

    private Button action(String title, int icon, Runnable run) {
        boolean primary = icon == SAVE;
        int ink = primary ? theme.onAccent : theme.accent;
        Button button = theme.button(title, run);
        button.setTextColor(new ColorStateList(new int[][]{{android.R.attr.state_enabled}, {}},
                new int[]{ink, theme.muted}));
        button.setBackground(theme.touch(primary ? theme.accent : theme.surface, 16));
        button.setPadding(dp(16), dp(10), dp(16), dp(10));
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setSingleLine(false);
        button.setCompoundDrawablePadding(dp(12));
        button.setCompoundDrawablesRelative(new Glyph(icon, ink, dp(22)), null, null, null);
        return button;
    }

    private String title(Design style) {
        String preset = FlowCollection.nameOf(style);
        if (preset != null) return preset;
        Art art = style.getArt();
        // The 3D patterns have virtual IDs, not Android string resources.
        if (art == Art.SPLATS) return "Gaussian Splatting 3D";
        if (art == Art.ORBIT) return t("Órbita 3D", "3D Orbit");
        return getContext().getString(StudioCanvasKt.getTitleRes(art));
    }

    private void refresh() {
        Map<String,Design> presets = STORE.presets(getContext());
        saved.removeAllViews();
        saved.addView(heading(t("Estilos guardados", "Saved styles")));
        if (presets.isEmpty()) {
            saved.addView(note(t("Guarda el estilo actual para volver a editarlo aquí.",
                    "Save the current style to edit it again here.")), gap(8));
            return;
        }
        append(presets.entrySet().iterator(), limit);
    }

    private void append(Iterator<Map.Entry<String,Design>> items, int count) {
        while (items.hasNext() && count-- > 0) {
            Map.Entry<String,Design> entry = items.next();
            saved.addView(row(entry.getKey(), entry.getValue()), gap(8));
        }
        if (!items.hasNext()) return;
        // Keep the loaded thumbnails and current scroll position intact.
        Button more = theme.button(t("Mostrar más", "Show more"), () -> {
            saved.removeViewAt(saved.getChildCount() - 1);
            limit += PAGE;
            append(items, PAGE);
        });
        more.setTextColor(theme.accent);
        more.setBackground(theme.touch(theme.surface, 16));
        saved.addView(more, gap(8));
    }

    private View row(String name, Design style) {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout load = new LinearLayout(getContext());
        load.setBackground(theme.touch(0, 14));
        load.setPadding(0, dp(4), 0, dp(4));
        load.setGravity(Gravity.CENTER_VERTICAL);
        String pattern = title(style);
        load.setContentDescription(t("Cargar ", "Load ") + name + ", " + pattern);
        load.setFocusable(true);
        load.setOnClickListener(v -> onLoad.invoke(style));
        load.addView(new Thumbnail(getContext(), scene, style, photo, theme), dp(54), dp(72));
        LinearLayout labels = new LinearLayout(getContext());
        labels.setOrientation(VERTICAL);
        labels.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        labels.setPaddingRelative(dp(12), 0, dp(4), 0);
        TextView text = theme.text(name, 16, theme.ink, true);
        text.setMaxLines(2);
        text.setEllipsize(TextUtils.TruncateAt.END);
        labels.addView(text);
        labels.addView(note(pattern), gap(2));
        labels.addView(theme.text(t("Cargar", "Load"), 14, theme.accent, true), gap(4));
        load.addView(labels, new LayoutParams(0, WRAP, 1));
        row.addView(load, new LayoutParams(0, WRAP, 1));

        ImageButton more = new ImageButton(getContext());
        more.setPadding(0, 0, 0, 0);
        more.setContentDescription(t("Opciones de ", "Options for ") + name);
        more.setBackground(theme.touch(theme.segment, 24));
        more.setImageDrawable(new Glyph(MORE, theme.ink, dp(22)));
        more.setOnClickListener(v -> options(name));
        row.addView(more, dp(48), dp(48));
        return row;
    }

    private void options(String name) {
        watch(PersonalPopup.actions(getContext(), name, new String[]{
                t("Reemplazar con el estilo actual", "Replace with current style"),
                t("Eliminar", "Delete")
        }, (menu, index) -> confirm(name, index == 0 ? design : null)));
    }

    private void confirm(String name, Design style) {
        boolean remove = style == null;
        String verb = remove ? t("Eliminar", "Delete") : t("Reemplazar", "Replace");
        String title = remove ? t("¿Eliminar este estilo?", "Delete this style?")
                : t("¿Reemplazar este estilo?", "Replace this style?");
        String message = remove
                ? t("Se quitará de la biblioteca. El fondo actual se mantendrá.",
                        "This removes it from the library. Your current wallpaper stays the same.")
                : t("Se sobrescribirán los ajustes guardados con los del estilo actual.",
                        "This overwrites the saved settings with your current style.");
        watch(PersonalPopup.confirm(getContext(), title, "“" + name + "”\n\n" + message, verb,
                () -> write(name, style)));
    }

    private void write(String name, Design style) {
        STORE.putPreset(getContext(), name, style);
        refresh();
        toast(style == null ? t("Estilo eliminado", "Style deleted") : t("Estilo guardado", "Style saved"));
    }

    private void share() {
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, STORE.encode(design));
        try {
            getContext().startActivity(Intent.createChooser(send, t("Compartir código", "Share code")));
        } catch (RuntimeException unavailable) {
            toast(t("No se pudo compartir el código", "Couldn’t share the code"));
        }
    }

    private void toast(String text) {
        Toast.makeText(getContext(), text, Toast.LENGTH_SHORT).show();
    }

    // Match Kotlin trim() before checking the exact key used by StudioStore.
    static String clean(String value) {
        int start = 0, end = value.length();
        while (start < end && blank(value.charAt(start))) start++;
        while (end > start && blank(value.charAt(end - 1))) end--;
        return value.substring(start, end);
    }

    private static boolean blank(char c) { return Character.isWhitespace(c) || Character.isSpaceChar(c); }

    private void prompt(boolean importing) {
        Dialog editor = new Dialog(getContext(), FolderTheme.isDark(getContext())
                ? android.R.style.Theme_Material_Dialog : android.R.style.Theme_Material_Light_Dialog);
        Context c = editor.getContext();
        FolderTheme colors = new FolderTheme(c);
        String label = importing ? t("Importar código", "Import code") : t("Guardar estilo", "Save style");
        editor.requestWindowFeature(Window.FEATURE_NO_TITLE);
        editor.setTitle(label);
        editor.setCanceledOnTouchOutside(true);
        Window window = editor.getWindow();
        window.setBackgroundDrawable(colors.box(colors.surface, 26));
        window.setDimAmount(.42f);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        ScrollView scroll = new ScrollView(c);
        if (Build.VERSION.SDK_INT >= 29) scroll.setForceDarkAllowed(false);
        LinearLayout fields = new LinearLayout(c);
        fields.setOrientation(VERTICAL);
        fields.setPadding(dp(18), dp(20), dp(18), dp(14));
        TextView heading = colors.text(label, 20, colors.ink, true);
        if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        fields.addView(heading);
        EditText field = new EditText(c);
        String hint = importing ? t("Código LC1", "LC1 code") : t("Nombre del estilo", "Style name");
        field.setHint(hint);
        field.setTextSize(16);
        field.setTextColor(colors.ink);
        field.setHintTextColor(colors.quiet);
        field.setHighlightColor(colors.selected);
        field.setBackgroundTintList(null);
        field.setBackground(colors.box(colors.card, 16));
        field.setPadding(dp(14), dp(8), dp(14), dp(8));
        field.setMinHeight(dp(48));
        field.setInputType(InputType.TYPE_CLASS_TEXT | (importing
                ? InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS : InputType.TYPE_TEXT_FLAG_CAP_SENTENCES));
        field.setSingleLine(true);
        field.setImeOptions(EditorInfo.IME_ACTION_DONE);
        // Retain one excess character so a pasted long value is never silently accepted.
        int max = importing ? CODE_LIMIT : NAME_LIMIT;
        field.setFilters(new InputFilter[] {new InputFilter.LengthFilter(max + 1)});
        fields.addView(field, gap(14));
        TextView info = colors.text("", 14, colors.quiet, false);
        info.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        fields.addView(info, gap(8));
        String ok = importing ? t("Cargar", "Load") : t("Guardar", "Save");
        LinearLayout footer = new LinearLayout(c);
        Button cancel = colors.button(t("Cancelar", "Cancel"), editor::cancel);
        cancel.setTextColor(colors.ink);
        cancel.setBackground(colors.touch(colors.surface, 24));
        Button accept = colors.button(ok, () -> {});
        for (Button button : new Button[]{cancel, accept}) {
            button.setPadding(dp(8), dp(6), dp(8), dp(6));
            button.setSingleLine(false);
            footer.addView(button, new LayoutParams(0, WRAP, 1));
        }
        fields.addView(footer, gap(16));
        scroll.addView(fields, MATCH, WRAP);
        editor.setContentView(scroll);
        Map<String,Design> names = STORE.presets(getContext());
        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable editable) {
                String text = clean(editable.toString());
                boolean longInput = editable.length() > max;
                Design restored = importing && !longInput && !text.isEmpty() ? STORE.decode(text) : null;
                boolean replacing = !importing && names.containsKey(text);
                boolean valid = !longInput && !text.isEmpty() && (!importing || restored != null);
                if (accept.getBackground() == null || accept.isEnabled() != valid) {
                    accept.setTextColor(valid ? colors.onAccent : colors.muted);
                    accept.setBackground(colors.touch(valid ? colors.accent : colors.segment, 24));
                }
                accept.setEnabled(valid);
                accept.setText(replacing ? t("Reemplazar", "Replace") : ok);
                if (longInput) {
                    info.setText(t("Máximo de ", "Maximum of ") + max + t(" caracteres", " characters"));
                } else if (importing) {
                    info.setText(text.isEmpty() ? t("Pega el código de un estilo.", "Paste a style code.")
                            : restored != null ? title(restored) : t("Código no válido", "Invalid code"));
                } else {
                    info.setText(replacing ? t("Ya existe un estilo con este nombre.", "This name is already in use.")
                            : t("Hasta 48 caracteres", "Up to 48 characters"));
                }
                accept.setOnClickListener(v -> {
                    if (!valid) return;
                    editor.dismiss();
                    if (importing) onLoad.invoke(restored);
                    else if (STORE.presets(getContext()).containsKey(text)) confirm(text, design);
                    else write(text, design);
                });
            }
        };
        field.addTextChangedListener(watcher);
        watcher.afterTextChanged(field.getText());
        field.setOnEditorActionListener((v, id, event) -> {
            if (id != EditorInfo.IME_ACTION_DONE) return false;
            if (accept.isEnabled()) accept.performClick();
            return true;
        });
        watch(editor);
        field.requestFocus();
        editor.show();
        window.setLayout(dp(Math.min(440, c.getResources().getConfiguration().screenWidthDp - 32)), WRAP);
    }

    private void watch(Dialog current) {
        dialog = current;
        current.setOnDismissListener(d -> { if (dialog == d) dialog = null; });
    }

    @Override protected void onDetachedFromWindow() {
        if (dialog != null) dialog.dismiss();
        super.onDetachedFromWindow();
    }

    /** Same scene, crop and decorations as Studio's Study preview. The worker
     * expires when idle, freeing the renderer's thread-local scene pool. */
    private static final class Thumbnail extends ImageView {
        private static final int WIDTH = 144, HEIGHT = 192;
        private static final Handler MAIN = new Handler(Looper.getMainLooper());
        private static final ThreadPoolExecutor WORKER = new ThreadPoolExecutor(0, 1, 5,
                TimeUnit.SECONDS, new LinkedBlockingQueue<>());
        private final Scene scene;
        private final Design style;
        private final Bitmap photo;
        private Future<?> job;
        private int generation;

        Thumbnail(Context context, Scene scene, Design style, Bitmap photo, FolderTheme theme) {
            super(context);
            this.scene = scene;
            this.style = style;
            this.photo = photo;
            setScaleType(ScaleType.CENTER_CROP);
            setBackground(theme.box(theme.segment, 12));
            setClipToOutline(true);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (getDrawable() != null || scene.getWidth() <= 0 || scene.getHeight() <= 0) return;
            Context app = getContext().getApplicationContext();
            int current = ++generation;
            job = WORKER.submit(() -> {
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                Bitmap output = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(output);
                float scale = Math.max((float) WIDTH / scene.getWidth(), (float) HEIGHT / scene.getHeight());
                canvas.translate((WIDTH - scene.getWidth() * scale) / 2, (HEIGHT - scene.getHeight() * scale) / 2);
                canvas.scale(scale, scale);
                StudioPreview.INSTANCE.draw(canvas, app, scene, style, 0, photo, false, null);
                MAIN.post(() -> {
                    if (current == generation && isAttachedToWindow()) setImageBitmap(output);
                });
            });
        }

        @Override protected void onDetachedFromWindow() {
            generation++;
            if (job != null) job.cancel(false);
            super.onDetachedFromWindow();
        }
    }

    /** Rounded strokes in a 24-unit viewport, independent of framework icons. */
    private static final class Glyph extends Drawable {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        final int size;

        Glyph(int type, int ink, int size) {
            this.size = size;
            setBounds(0, 0, size, size);
            paint.setColor(ink);
            paint.setStrokeWidth(1.9f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStyle(Paint.Style.STROKE);
            switch (type) {
                case SAVE:
                    path.moveTo(5, 21); path.lineTo(5, 5); path.quadTo(5, 3, 7, 3);
                    path.lineTo(17, 3); path.quadTo(19, 3, 19, 5); path.lineTo(19, 21);
                    path.lineTo(12, 16); path.close();
                    path.moveTo(9, 9); path.lineTo(15, 9); path.moveTo(12, 6); path.lineTo(12, 12);
                    break;
                case DOWNLOAD:
                    path.moveTo(12, 3); path.lineTo(12, 15);
                    path.moveTo(7, 10); path.lineTo(12, 15); path.lineTo(17, 10);
                    path.moveTo(3, 15); path.lineTo(3, 18); path.quadTo(3, 20, 5, 20);
                    path.lineTo(19, 20); path.quadTo(21, 20, 21, 18); path.lineTo(21, 15);
                    break;
                case SHARE:
                    path.addCircle(6, 12, 2.6f, Path.Direction.CW);
                    path.addCircle(18, 5, 2.6f, Path.Direction.CW);
                    path.addCircle(18, 19, 2.6f, Path.Direction.CW);
                    path.moveTo(8.3f, 10.7f); path.lineTo(15.7f, 6.3f);
                    path.moveTo(8.3f, 13.3f); path.lineTo(15.7f, 17.7f);
                    break;
                case IMPORT:
                    path.addRoundRect(5, 5, 19, 21, 2, 2, Path.Direction.CW);
                    path.addRoundRect(9, 3, 15, 7, 1, 1, Path.Direction.CW);
                    path.moveTo(9, 12); path.lineTo(15, 12);
                    path.moveTo(9, 16); path.lineTo(13, 16);
                    break;
                case MORE:
                    paint.setStyle(Paint.Style.FILL);
                    for (int y = 5; y <= 19; y += 7) path.addCircle(12, y, 1.8f, Path.Direction.CW);
                    break;
            }
        }

        @Override public void draw(Canvas canvas) {
            Rect r = getBounds();
            int save = canvas.save();
            canvas.translate(r.left, r.top);
            canvas.scale(r.width() / 24f, r.height() / 24f);
            canvas.drawPath(path, paint);
            canvas.restoreToCount(save);
        }

        @Override public int getIntrinsicWidth() { return size; }
        @Override public int getIntrinsicHeight() { return size; }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
