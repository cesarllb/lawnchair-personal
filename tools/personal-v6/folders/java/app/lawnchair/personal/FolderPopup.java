package app.lawnchair.personal;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static app.lawnchair.personal.FolderPattern.*;

import android.animation.ValueAnimator;
import android.app.Dialog;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.PathInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import app.lawnchair.ui.preferences.visual.Finish;
import app.lawnchair.ui.preferences.visual.SurfaceEffects;
import app.lawnchair.util.LawnchairUtilsKt;
import com.android.launcher3.Launcher;
import com.android.launcher3.folder.FolderIcon;
import com.android.launcher3.model.data.FolderInfo;
import com.android.launcher3.model.data.ItemInfo;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import com.android.launcher3.touch.ItemClickHandler;
import java.util.ArrayList;

/** Optional shaped tap surface. Drag opens, app pairs and management use the original Folder. */
public final class FolderPopup extends Dialog implements View.OnAttachStateChangeListener {
    private final Launcher home;
    private final FolderIcon anchor;
    private final FolderInfo info;
    private final FolderTheme theme;
    private final int kind, cols, rows, capacity, pages;
    private final ArrayList<ItemInfo> items;
    private final ArrayList<FolderIcons> loaders = new ArrayList<>();
    private final FrameLayout root;
    private final LinearLayout stage;
    private final Plate plate;
    private final Button name;
    private final ImageButton previous, next;
    private final boolean es, rtl;
    private int page, width, height;
    private boolean closing;
    private float fromX, fromY, small;

    /** Compact desktop cells may have less space than the profile's nominal icon size. */
    public static int compactSize(View source, int stock, int offset) {
        if (!(source instanceof FolderIcon)) return stock;
        FolderIcon icon = (FolderIcon) source;
        FolderInfo info = icon.mInfo;
        if (info == null || info.container != -100 || info.spanX != 1 || info.spanY != 1) return stock;
        android.widget.TextView label = icon.getFolderName();
        if (label == null || label.getVisibility() != View.VISIBLE
                || !(label.getLayoutParams() instanceof FrameLayout.LayoutParams)) return stock;
        int top = icon.getPaddingTop();
        int labelTop = top + ((FrameLayout.LayoutParams) label.getLayoutParams()).topMargin;
        int height = icon.getMeasuredHeight();
        if (height > 0) {
            int line = (int) Math.ceil(label.getPaint().descent() - label.getPaint().ascent());
            labelTop = Math.min(labelTop, height - line);
        }
        int gap = Math.round(2 * icon.getResources().getDisplayMetrics().density);
        int room = labelTop - top - offset - gap;
        return Math.min(stock, Math.max(stock / 2, room));
    }

    public static boolean open(FolderIcon icon) {
        if (icon == null || icon.mInfo == null || !icon.isAttachedToWindow()) return false;
        FolderInfo info = icon.mInfo;
        if (info.container != -100 && info.container != -101) return false;
        int kind = FolderPresentation.shape(info);
        if (kind == CLASSIC || icon.getFolder() == null || icon.getFolder().isDestroyed()
                || icon.getFolder().isOpen() || info.getContents().isEmpty() || FolderLook.apps(info) < 0)
            return false;
        Launcher home;
        try {
            home = Launcher.getLauncher(icon.getContext());
        } catch (IllegalArgumentException | ClassCastException secondarySurface) {
            return false;
        }
        if (home == null || home.isFinishing() || home.isDestroyed()) return false;
        if (icon.previewFade != 0) return true;
        FolderPopup popup = new FolderPopup(home, icon, kind);
        try {
            popup.show();
            return true;
        } catch (WindowManager.BadTokenException detached) {
            return false;
        }
    }

    private FolderPopup(Launcher launcher, FolderIcon icon, int shape) {
        super(launcher);
        home = launcher;
        anchor = icon;
        info = icon.mInfo;
        theme = new FolderTheme(home);
        es = NestedFolders.es(home);
        rtl = icon.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        kind = shape;
        cols = FolderPresentation.width(kind);
        rows = FolderPresentation.height(kind);
        items = new ArrayList<>(info.getContents());
        capacity = FolderPattern.capacity(kind, cols, rows);
        pages = (items.size() + capacity - 1) / capacity;

        requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setWindowAnimations(0);
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setDimAmount(.28f);
        root = new FrameLayout(home);
        root.setOnClickListener(v -> cancel());
        stage = new LinearLayout(home);
        stage.setOrientation(LinearLayout.VERTICAL);
        stage.setGravity(Gravity.CENTER_HORIZONTAL);
        stage.setAlpha(0);
        plate = new Plate();
        stage.addView(plate, MATCH_PARENT, 1);
        LinearLayout bar = new LinearLayout(home);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(theme.box(theme.surface, 26));
        previous = pages == 1 ? null : action(FolderTheme.NEXT, es ? "Anterior" : "Previous page", () -> change(-1));
        next = pages == 1 ? null : action(FolderTheme.NEXT, es ? "Siguiente" : "Next page", () -> change(1));
        if (pages > 1) {
            previous.setRotation(rtl ? 0 : 180);
            next.setRotation(rtl ? 180 : 0);
            bar.addView(previous, dp(44), dp(48));
        }
        else bar.addView(action(FolderTheme.CLOSE, es ? "Cerrar" : "Close", this::cancel), dp(48), dp(48));
        name = theme.button("", () -> manage(null));
        name.setTextColor(theme.ink);
        name.setSingleLine();
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setPadding(dp(2), 0, dp(2), 0);
        name.setBackground(theme.touch(Color.TRANSPARENT, 24));
        bar.addView(name, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));
        if (pages > 1) bar.addView(next, dp(44), dp(48));
        bar.addView(action(FolderTheme.EDIT, es ? "Editar popup" : "Edit popup", () -> {
            dismiss();
            if (valid()) new FolderOptions(home, anchor, FolderSession.POPUP).onLongClick(anchor);
        }), dp(48), dp(48));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(48));
        lp.topMargin = dp(10);
        stage.addView(bar, lp);
        root.addView(stage);
        setContentView(root);
        window.setLayout(MATCH_PARENT, MATCH_PARENT);
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            if (r - l > 0 && b - t > 0 && (r-l != or-ol || b-t != ob-ot)) place(r-l, b-t);
        });
    }

    private int dp(int n) { return theme.dp(n); }

    private ImageButton action(int icon, String description, Runnable click) {
        ImageButton button = new ImageButton(home);
        button.setBackground(theme.touch(Color.TRANSPARENT, 24));
        button.setImageDrawable(theme.symbol(icon, theme.ink, 21));
        button.setContentDescription(description);
        button.setOnClickListener(v -> click.run());
        return button;
    }

    private boolean valid() {
        return !home.isFinishing() && !home.isDestroyed() && anchor.isAttachedToWindow()
                && anchor.mInfo == info && !anchor.getFolder().isDestroyed();
    }

    private void manage(FolderInfo child) {
        dismiss();
        if (!valid()) return;
        anchor.getFolder().openStandard();
        if (child != null && info.getContents().contains(child))
            new NestedPanel(home, anchor).open(child);
    }

    private void place(int availableW, int availableH) {
        if (!valid()) { dismiss(); return; }
        boolean initial = width == 0;
        int margin = dp(14), footer = dp(58);
        float ratio = FolderPresentation.aspect(kind);
        width = Math.min(dp(ratio > 1 ? 320 : 262),
                Math.min(availableW - margin * 2, Math.round((availableH - footer - margin * 2) * ratio)));
        if (width < dp(155)) { manage(null); return; }
        height = Math.round(width / ratio);
        int[] location = new int[2], origin = new int[2];
        root.getLocationOnScreen(origin);
        anchor.getLocationOnScreen(location);
        Rect bounds = new Rect();
        anchor.getStudioBounds(bounds);
        if (bounds.isEmpty()) bounds.set(0, 0, anchor.getWidth(), anchor.getHeight());
        float x = location[0] - origin[0] + bounds.exactCenterX();
        float y = location[1] - origin[1] + bounds.exactCenterY();
        boolean near = FolderPresentation.contextual(info);
        int left = Math.round((near ? x : availableW * .5f) - width * .5f);
        int top = Math.round((near ? y : availableH * .5f) - height * .5f);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(width, height + footer,
                Gravity.LEFT | Gravity.TOP);
        params.leftMargin = Math.max(margin, Math.min(availableW - margin - width, left));
        params.topMargin = Math.max(margin, Math.min(availableH - margin - height - footer, top));
        plate.setLayoutParams(new LinearLayout.LayoutParams(width, height));
        stage.setLayoutParams(params);
        stage.setPivotX(width * .5f);
        stage.setPivotY(height * .5f);
        int motion = FolderPresentation.entrance(info);
        fromX = motion == 0 ? x - params.leftMargin - width * .5f : 0;
        fromY = motion == 0 ? y - params.topMargin - height * .5f
                : motion == FolderPresentation.RISE ? dp(32) : 0;
        small = motion == 0 ? FolderMotion.scale(width, height, bounds.width(), bounds.height()) : 1;
        showPage();
        if (initial && !closing) {
            stage.setTranslationX(fromX);
            stage.setTranslationY(fromY);
            stage.setScaleX(small);
            stage.setScaleY(small);
            stage.animate().withLayer().translationX(0).translationY(0).scaleX(1).scaleY(1).alpha(1)
                    .setInterpolator(new PathInterpolator(.2f, 0, 0, 1)).setDuration(245).start();
        }
    }

    private void clearIcons() {
        for (FolderIcons loader : loaders) loader.clear();
        loaders.clear();
    }

    private void change(int delta) {
        if (!closing && page + delta >= 0 && page + delta < pages) {
            page += delta;
            showPage();
            name.announceForAccessibility(name.getText());
        }
    }

    private void showPage() {
        clearIcons();
        plate.removeAllViews();
        String text = NestedFolders.name(home, info);
        name.setText(pages > 1 ? text + "  ·  " + (page + 1) + "/" + pages : text);
        name.setContentDescription(name.getText() + (es ? ", ver carpeta completa" : ", show full folder"));
        if (pages > 1) {
            previous.setEnabled(page > 0);
            next.setEnabled(page + 1 < pages);
            previous.setAlpha(previous.isEnabled() ? 1 : .35f);
            next.setAlpha(next.isEnabled() ? 1 : .35f);
        }
        int offset = capacity * page;
        int count = Math.min(capacity, items.size() - offset);
        LargeFolderGrid grid = new LargeFolderGrid(kind, cols, rows, count, 0);
        RectF cells = plate.geometry(width, height);
        grid.iconSize(cells.width(), cells.height());
        for (int draw = 0; draw < count; ++draw) {
            int i = grid.drawSlot(draw);
            int side = Math.round(grid.sizeAt(i));
            int hit = Math.max(side, dp(44));
            ImageView tile = new ImageView(home);
            tile.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int pad = (hit - side) / 2;
            tile.setPadding(pad, pad, pad, pad);
            tile.setBackground(theme.touch(Color.TRANSPARENT, 24));
            tile.setFocusable(true);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(hit, hit, Gravity.LEFT | Gravity.TOP);
            lp.leftMargin = Math.round(cells.left + grid.centerX(i, rtl) * cells.width() - hit * .5f);
            lp.topMargin = Math.round(cells.top + grid.centerY(i) * cells.height() - hit * .5f);
            ItemInfo item = items.get(offset + i);
            if (item instanceof FolderInfo) {
                FolderInfo child = (FolderInfo) item;
                tile.setContentDescription(NestedFolders.name(home, child));
                tile.setImageDrawable(NestedFolders.badge(home, child, side));
                tile.setOnClickListener(v -> manage(child));
            } else {
                WorkspaceItemInfo app = (WorkspaceItemInfo) item;
                tile.setContentDescription(app.contentDescription == null ? app.title : app.contentDescription);
                FolderIcons loader = new FolderIcons();
                loaders.add(loader);
                loader.bind(home, app, tile::setImageDrawable);
                tile.setOnClickListener(v -> {
                    dismiss();
                    if (valid() && info.getContents().contains(app))
                        ItemClickHandler.onClickAppShortcut(anchor, app, home);
                });
            }
            plate.addView(tile, lp);
        }
    }

    @Override public void cancel() {
        if (closing) return;
        if (!ValueAnimator.areAnimatorsEnabled() || !stage.isLaidOut()) { dismiss(); return; }
        closing = true;
        stage.animate().cancel();
        stage.animate().withLayer().translationX(fromX).translationY(fromY).scaleX(small).scaleY(small).alpha(0)
                .setDuration(175).setInterpolator(new PathInterpolator(.3f, 0, .2f, 1))
                .withEndAction(this::dismiss).start();
    }

    @Override protected void onStart() {
        super.onStart();
        anchor.addOnAttachStateChangeListener(this);
        anchor.previewFade = 255;
        anchor.invalidate();
    }

    @Override protected void onStop() {
        stage.animate().cancel();
        anchor.removeOnAttachStateChangeListener(this);
        anchor.previewFade = 0;
        anchor.invalidate();
        clearIcons();
        super.onStop();
    }

    @Override public void onViewDetachedFromWindow(View v) { dismiss(); }
    @Override public void onViewAttachedToWindow(View v) {}

    private final class Plate extends FrameLayout {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF cells = new RectF();
        final Path outline = new Path();
        final int color, slop;
        final boolean blur;
        private float downX, downY;
        private boolean swiping;

        Plate() {
            super(home);
            setWillNotDraw(false);
            setClickable(true);
            slop = ViewConfiguration.get(home).getScaledTouchSlop();
            Finish finish = SurfaceEffects.style(home, "folders");
            int tint = LawnchairUtilsKt.resolveFolderPreviewColor(home);
            int opacity = finish.getMode() == 0 ? LawnchairUtilsKt.originalFolderAlpha(home) * 100 / 255
                    : finish.getOpacity();
            color = FolderGlass.tint(tint, opacity);
            blur = finish.getMode() == 2;
        }

        RectF geometry(int w, int h) {
            cells.set(0, 0, w, h);
            outline.rewind();
            if (kind == TRIANGLE) new FolderTriangle().path(outline, w * .5f, h * .5f, w);
            else if (FolderSilhouette.custom(kind)) FolderSilhouette.path(outline, cells, kind);
            else {
                float radius = Math.min(w, h) * FolderArt.rounding(FolderArt.expandedShape(kind));
                outline.addRoundRect(cells, radius, radius, Path.Direction.CW);
            }
            float padding = Math.min(w, h) * (trio(kind) ? .025f : .052f);
            cells.inset(padding, padding);
            invalidate();
            return cells;
        }

        @Override protected void onDraw(Canvas canvas) {
            if (blur) LiveBackdrop.popup(anchor, this, canvas, "folders", outline);
            paint.setColor(color);
            canvas.drawPath(outline, paint);
            if (trio(kind) || kind == RADIAL) LargeFolderPanel.hub(canvas, cells, kind, paint);
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                downX = event.getX();
                downY = event.getY();
                swiping = false;
            }
            return pages > 1 && event.getActionMasked() == MotionEvent.ACTION_MOVE && swipe(event);
        }

        private boolean swipe(MotionEvent e) {
            float dx = Math.abs(e.getX() - downX);
            return swiping |= dx > slop && dx > Math.abs(e.getY() - downY);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_UP && pages > 1 && swipe(event)) {
                float dx = event.getX() - downX;
                if (Math.abs(dx) >= Math.max(2 * slop, dp(28))) change((dx < 0) != rtl ? 1 : -1);
            }
            return true;
        }
    }
}
