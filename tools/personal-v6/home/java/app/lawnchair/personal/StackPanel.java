package app.lawnchair.personal;

import android.appwidget.AppWidgetProviderInfo;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** A static provider preview never competes with the desktop for AppWidgetHost callbacks. */
final class StackPanel {
    private final StackEditor c;
    private final FolderTheme theme;
    private final LinearLayout preview, rows, notice;
    private final ScrollView scroll;
    private final Button add;
    private final TextView count, hint;
    private final ExecutorService images = Executors.newSingleThreadExecutor();
    private int generation;
    private final boolean dark;
    private float startX, startY;

    StackPanel(StackEditor editor) {
        c = editor;
        theme = new FolderTheme(c);
        dark = FolderTheme.isDark(c);
        Window window = c.getWindow();
        int surface = dark ? 0xff121218 : theme.surface;
        window.setStatusBarColor(surface);
        window.setNavigationBarColor(surface);
        window.getDecorView().setSystemUiVisibility(dark ? 0 :
                View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        LinearLayout root = layout(true);
        root.setBackgroundColor(surface);
        if (Build.VERSION.SDK_INT >= 29) root.setForceDarkAllowed(false);
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
        }
        int pad = dp(16);
        LinearLayout body = layout(true);
        body.setPadding(pad, dp(6), pad, dp(12));
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(body, Math.min(c.getResources().getDisplayMetrics().widthPixels, dp(580)), MATCH_PARENT);
        c.setContentView(root);
        LinearLayout bar = layout(false);
        bar.addView(action("←", t("Volver", "Back"), c::finish), dp(48), dp(48));
        TextView title = theme.text(t("Pila de widgets", "Widget stack"), 21, theme.ink, true);
        bar.addView(title, weight());
        count = theme.text("", 14, theme.accent, true);
        count.setPadding(dp(12), dp(6), dp(12), dp(6));
        count.setBackground(theme.box(theme.selected, 24));
        bar.addView(count);
        body.addView(bar, MATCH_PARENT, WRAP_CONTENT);
        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        scroll.setPadding(0, dp(10), 0, dp(8));
        body.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f));
        LinearLayout content = layout(true);
        scroll.addView(content, MATCH_PARENT, WRAP_CONTENT);
        preview = layout(true);
        preview.setPadding(pad, pad, pad, dp(10));
        preview.setBackground(theme.box(dark ? 0xff312753 : 0xffe8dfff, 24));
        content.addView(preview, MATCH_PARENT, WRAP_CONTENT);
        TextView header = theme.text(t("En la pila", "In this stack"), 17, theme.ink, true);
        header.setPadding(dp(4), dp(18), dp(4), dp(4));
        content.addView(header);
        hint = theme.text("", 14, theme.quiet, false);
        hint.setPadding(dp(4), 0, dp(4), dp(12));
        content.addView(hint);
        rows = layout(true);
        content.addView(rows, MATCH_PARENT, WRAP_CONTENT);
        notice = layout(false);
        notice.setVisibility(View.GONE);
        notice.setPadding(dp(12), dp(6), dp(6), dp(6));
        notice.setBackground(theme.box(theme.segment, 18));
        body.addView(notice, MATCH_PARENT, WRAP_CONTENT);
        add = theme.button("", () -> c.add(false));
        add.setTextSize(16);
        add.setBackground(theme.touch(theme.accent, 30));
        add.setTextColor(theme.onAccent);
        add.setMinHeight(dp(56));
        LinearLayout.LayoutParams bottom = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        bottom.topMargin = dp(8);
        body.addView(add, bottom);
    }

    private String t(String es, String en) { return c.text(es, en); }
    private int dp(float n) { return theme.dp(n); }
    private LinearLayout layout(boolean column) {
        LinearLayout v = new LinearLayout(c);
        v.setOrientation(column ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        if (!column) v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }
    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f);
    }
    private TextView action(String icon, String label, Runnable click) {
        TextView v = theme.text(icon, 24, theme.ink, false);
        v.setContentDescription(label);
        v.setFocusable(true);
        v.setGravity(Gravity.CENTER);
        v.setBackground(theme.touch(0, 24));
        if (click != null) v.setOnClickListener(ignore -> click.run());
        return v;
    }

    private String label(AppWidgetProviderInfo p) {
        if (p != null) {
            try {
                CharSequence name = p.loadLabel(c.getPackageManager());
                if (!TextUtils.isEmpty(name)) return name.toString();
            } catch (RuntimeException ignored) {}
            return p.provider.getPackageName();
        }
        return t("Widget no disponible", "Widget unavailable");
    }

    private String app(AppWidgetProviderInfo p) {
        if (p == null) return t("Comprueba la aplicación", "Check the app");
        try { return p.getProfile().equals(android.os.Process.myUserHandle())
                ? c.getPackageManager().getApplicationLabel(c.getPackageManager()
                    .getApplicationInfo(p.provider.getPackageName(), 0)).toString()
                : t("Perfil de trabajo", "Work profile"); }
        catch (Exception e) { return p.provider.getPackageName(); }
    }

    private ImageView image(AppWidgetProviderInfo p, boolean large) {
        ImageView v = new ImageView(c);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        v.setImageDrawable(c.getPackageManager().getDefaultActivityIcon());
        if (p == null) return v;
        int token = generation;
        int density = c.getResources().getDisplayMetrics().densityDpi;
        images.execute(() -> {
            Drawable picture = null;
            if (large && p.previewImage != 0) {
                try { picture = p.loadPreviewImage(c, density); }
                catch (RuntimeException ignored) {}
            }
            boolean fallback = picture == null;
            if (fallback) {
                try { picture = p.loadIcon(c, density); }
                catch (RuntimeException ignored) {}
            }
            Drawable result = picture;
            c.runOnUiThread(() -> {
                if (token != generation) return;
                if (large && fallback) v.setPadding(0, dp(16), 0, dp(16));
                if (result != null) v.setImageDrawable(result);
            });
        });
        return v;
    }

    void show(List<Integer> pages, int active, boolean waiting) {
        generation++;
        count.setText(pages.size() + " / " + StackFlow.LIMIT);
        boolean full = pages.size() >= StackFlow.LIMIT;
        add.setEnabled(!waiting && !full);
        add.setAlpha(add.isEnabled() ? 1f : .6f);
        add.setText(full ? t("Pila completa", "Stack full") : t("＋  Añadir widget", "＋  Add widget"));
        hint.setText(pages.size() == 1 ? t("Añade otro widget para alternar entre ellos.",
                "Add another widget to switch between them.") : pages.size() == 2 ?
                t("Toca para mostrar. En Inicio, desliza de lado.", "Tap to show. Swipe sideways on Home.")
                : t("Toca para mostrar. Arrastra para ordenar.", "Tap to show. Drag to reorder."));
        preview.removeAllViews();
        rows.removeAllViews();
        for (int i = 0; i < pages.size(); i++) {
            int id = pages.get(i);
            AppWidgetProviderInfo p = c.info(id);
            String name = label(p);
            boolean chosen = id == active;
            if (chosen) preview(pages, i, p, name);
            LinearLayout row = layout(false);
            GradientDrawable shape = theme.box(chosen ? theme.selected : theme.card, 6);
            float a = dp(i == 0 ? 22 : 6), b = dp(i + 1 == pages.size() ? 22 : 6);
            shape.setCornerRadii(new float[]{a,a,a,a,b,b,b,b});
            row.setBackground(shape);
            row.setClipToOutline(true);
            LinearLayout pick = layout(false);
            pick.setMinimumHeight(dp(66));
            pick.setPadding(dp(12), dp(9), dp(6), dp(9));
            pick.setBackground(theme.touch(Color.TRANSPARENT, 6));
            pick.setOnClickListener(v -> c.select(id));
            pick.setFocusable(true);
            pick.setSelected(chosen);
            pick.addView(image(p, false), dp(34), dp(34));
            LinearLayout labels = layout(true);
            labels.setPadding(dp(10), 0, dp(4), 0);
            TextView primary = theme.text(name, 15, theme.ink, true);
            primary.setMaxLines(2);
            primary.setEllipsize(TextUtils.TruncateAt.END);
            labels.addView(primary);
            TextView detail = theme.text(i == 0 ? t("Original", "Original") : app(p), 13, theme.quiet, false);
            detail.setPadding(0, dp(3), 0, 0);
            detail.setSingleLine();
            detail.setEllipsize(TextUtils.TruncateAt.END);
            labels.addView(detail);
            pick.addView(labels, weight());
            if (chosen) {
                ImageView check = new ImageView(c);
                check.setImageDrawable(theme.symbol(FolderTheme.CHECK, theme.accent, 21));
                pick.addView(check, dp(22), dp(22));
            }
            row.addView(pick, weight());
            if (i > 0) {
                if (pages.size() > 2) {
                    TextView handle = action("≡", t("Reordenar ", "Reorder ") + name, null);
                    row.addView(handle, dp(48), dp(48));
                    new StackDrag(c, rows, scroll, id, i, handle);
                }
                row.addView(action("×", t("Quitar ", "Remove ") + name, () -> c.remove(id)), dp(48), dp(48));
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            lp.topMargin = i > 0 ? dp(3) : 0;
            rows.addView(row, lp);
        }
    }

    private void preview(List<Integer> pages, int index, AppWidgetProviderInfo p, String name) {
        ImageView picture = image(p, true);
        int height = Math.max(92, Math.min(160, c.getResources().getConfiguration().screenHeightDp / 5));
        preview.addView(picture, MATCH_PARENT, dp(height));
        LinearLayout meta = layout(false);
        meta.setPadding(0, dp(10), 0, 0);
        meta.addView(image(p, false), dp(26), dp(26));
        TextView caption = theme.text(name, 15, theme.ink, true);
        caption.setPadding(dp(9), 0, dp(5), 0);
        caption.setMaxLines(2);
        caption.setEllipsize(TextUtils.TruncateAt.END);
        meta.addView(caption, weight());
        if (index > 0 && StackEditor.reconfigurable(p)) {
            meta.addView(action("⚙", t("Configurar widget", "Configure widget"),
                    () -> c.configure(pages.get(index))), dp(48), dp(48));
        }
        if (pages.size() > 1) {
            for (int i = 0; i < pages.size(); i++) {
                View dot = new View(c);
                dot.setBackground(theme.box(i == index ? theme.accent : theme.quiet, 5));
                dot.setAlpha(i == index ? 1f : .48f);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(i == index ? 15 : 6), dp(6));
                lp.setMarginStart(dp(4));
                meta.addView(dot, lp);
            }
        }
        preview.addView(meta, MATCH_PARENT, WRAP_CONTENT);
        picture.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { startX = e.getX(); startY = e.getY(); }
            if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                float dx = e.getX() - startX, dy = e.getY() - startY;
                if (Math.abs(dx) > dp(32) && Math.abs(dx) > Math.abs(dy) && pages.size() > 1) {
                    boolean next = (dx < 0) != (v.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
                    c.select(pages.get((index + (next ? 1 : -1) + pages.size()) % pages.size()));
                }
            }
            return true;
        });
    }

    void busy() { add.setEnabled(false); }
    void added() {
        scroll.post(() -> scroll.smoothScrollTo(0, 0));
        Toast.makeText(c, t("Widget añadido", "Widget added"), Toast.LENGTH_SHORT).show();
    }
    void undo(Runnable action) {
        message(t("Widget quitado", "Widget removed"), t("Deshacer", "Undo"), action);
    }
    void error(boolean alternate) {
        message(t("No se pudo añadir. La pila sigue igual.", "Couldn't add the widget. Your stack hasn't changed."),
                alternate ? t("Usar Inicio", "Use Home") : t("Reintentar", "Retry"), () -> c.add(alternate));
    }
    private void message(String label, String button, Runnable action) {
        notice.removeAllViews();
        notice.addView(theme.text(label, 14, theme.ink, false), weight());
        Button b = theme.button(button, action);
        b.setTextColor(theme.accent);
        notice.addView(b);
        notice.setVisibility(View.VISIBLE);
        notice.announceForAccessibility(label);
    }
    void hideUndo() { notice.setVisibility(View.GONE); }
    void destroy() { generation++; images.shutdownNow(); }
}
