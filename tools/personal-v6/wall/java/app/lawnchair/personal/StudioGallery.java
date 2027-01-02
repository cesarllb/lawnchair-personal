package app.lawnchair.personal;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;

import java.util.Collections;

import app.lawnchair.studio.Art;
import app.lawnchair.studio.Design;
import app.lawnchair.studio.Motion;
import app.lawnchair.studio.Page;
import app.lawnchair.studio.Pulse;
import app.lawnchair.studio.Scene;
import kotlin.Unit;
import kotlin.jvm.functions.Function1;

/** The carousel and grid share native Pages, one selection and Studio's existing draft. */
public final class StudioGallery extends LinearLayout {
    private static final int WRAP = LayoutParams.WRAP_CONTENT, MATCH = LayoutParams.MATCH_PARENT;
    private static final int DURATION = 2400, INTERVAL = 56;
    private static final Scene PREVIEW = new Scene(360, 640, 0, Collections.emptyList());
    private static final Pulse[] PULSES = new Pulse[25];
    static {
        for (int i = 0; i < PULSES.length; i++) {
            PULSES[i] = new Pulse(157, 304, i / (float) (PULSES.length - 1));
        }
    }

    private Function1<Design, Unit> select;
    private Design current;
    private Bitmap photo;
    private final boolean es;
    private final FolderTheme theme;
    private final TextView status;
    private final GradientDrawable cardBackground;
    private final Button toggle, action;
    private final View replay;
    private final HorizontalScrollView strip;
    private final Grid grid;
    private final Tile[] tiles = new Tile[FlowCollection.ALL.length];
    private final Rect visibleBounds = new Rect();
    private final Runnable begin = this::start;
    private final Runnable frame = this::advance;
    private long started;
    private int selected = -1;
    private boolean expanded, scrolling;

    public static Function1<Context, View> factory() {
        return StudioGallery::new;
    }

    public static Function1<View, Unit> bind(Design current, Function1<Design, Unit> update, Bitmap photo) {
        return view -> {
            StudioGallery row = (StudioGallery) view;
            row.select = update;
            row.display(current, photo);
            return Unit.INSTANCE;
        };
    }

    private void display(Design next, Bitmap image) {
        if (next.equals(current) && image == photo) return;
        current = next;
        int index = FlowCollection.selected(next);
        boolean edited = index >= 0 && !next.equals(FlowCollection.ALL[index].design);
        String name = FlowCollection.nameOf(next);
        boolean active = next.getArt() == Art.FLOW;
        if (name == null) {
            status.setText(active ? str("Personalizado", "Custom") : str("9 diseños", "9 designs"));
        } else {
            status.setText(edited ? name + str(" · Editado", " · Edited") : name);
        }
        status.setTextColor(active ? theme.accent : theme.quiet);
        cardBackground.setStroke(active ? dp(2) : 0, theme.accent);
        action.setVisibility(!active || edited ? VISIBLE : GONE);
        action.setText(edited ? str("Restaurar ", "Restore ") + name
                : str("Usar Flow con mis ajustes", "Use Flow with my settings"));
        for (int i = 0; i < tiles.length; i++) {
            Tile tile = tiles[i];
            if (tile.isSelected() != (i == index)) {
                tile.setSelected(i == index);
                tile.invalidate();
            }
            tile.show(i == index ? next : FlowCollection.ALL[i].design);
            if (image != photo && !tile.design.getGradient()) tile.invalidate();
        }
        photo = image;
        if (selected != index && index >= 0) post(this::reveal);
        selected = index;
    }

    private StudioGallery(Context context) {
        super(context);
        es = "es".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
        theme = new FolderTheme(context);
        setOrientation(VERTICAL);

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(VERTICAL);
        cardBackground = theme.box(theme.card, 22);
        card.setBackground(cardBackground);
        card.setPadding(dp(12), dp(10), dp(12), dp(12));
        addView(card, new LayoutParams(MATCH, WRAP));

        LinearLayout top = new LinearLayout(context);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout title = new LinearLayout(context);
        title.setOrientation(VERTICAL);
        title.addView(heading("Flow"));
        status = theme.text("", 13, theme.quiet, false);
        status.setPadding(0, dp(3), 0, 0);
        status.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        title.addView(status);
        top.addView(title, new LayoutParams(0, WRAP, 1));

        replay = new View(context) {
            final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                int save = c.save();
                c.translate(getWidth() * .5f, getHeight() * .5f);
                c.scale(theme.density, theme.density);
                ink.setColor(theme.accent);
                ink.setStyle(Paint.Style.STROKE);
                ink.setStrokeWidth(2);
                ink.setStrokeCap(Paint.Cap.ROUND);
                c.drawArc(-8, -8, 8, 8, -140, 296, false, ink);
                c.drawLine(-7,-10,-7,-4,ink);
                c.drawLine(-7,-4,-1,-4,ink);
                c.restoreToCount(save);
            }
            @Override public CharSequence getAccessibilityClassName() { return Button.class.getName(); }
        };
        String replayLabel = str("Repetir animación", "Replay animation");
        replay.setContentDescription(replayLabel);
        replay.setTooltipText(replayLabel);
        replay.setFocusable(true);
        replay.setBackground(theme.touch(Color.TRANSPARENT, 24));
        replay.setOnClickListener(v -> start());
        top.addView(replay, new LayoutParams(dp(48),dp(48)));
        toggle = theme.button(str("Ver todas", "View all"), this::toggleGrid);
        toggle.setTextColor(theme.accent);
        toggle.setBackground(theme.touch(theme.selected, 20));
        toggle.setPadding(dp(12), 0, dp(12), 0);
        toggle.setMaxWidth(dp(124));
        top.addView(toggle, new LayoutParams(WRAP, WRAP));
        card.addView(top, new LayoutParams(MATCH, WRAP));

        grid = new Grid(context);
        strip = new HorizontalScrollView(context) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                grid.availableWidth = MeasureSpec.getSize(widthSpec);
                super.onMeasure(widthSpec, heightSpec);
            }
        };
        strip.setHorizontalScrollBarEnabled(false);
        strip.setOverScrollMode(OVER_SCROLL_NEVER);
        strip.addView(grid, new HorizontalScrollView.LayoutParams(WRAP, WRAP));
        for (int i = 0; i < tiles.length; i++) {
            int index = i;
            Tile tile = new Tile(context, FlowCollection.ALL[i]);
            tile.setOnClickListener(v -> {
                // A second tap replays the sample. Only Restore discards edits.
                if (select != null && index != selected) select.invoke(FlowCollection.ALL[index].design);
                start();
            });
            grid.addView(tiles[i] = tile);
        }
        strip.setOnScrollChangeListener((v, x, y, oldX, oldY) -> {
            if (x == oldX) return;
            scrolling = true;
            stop();
            postDelayed(begin, 160);
        });
        LayoutParams previews = new LayoutParams(MATCH, WRAP);
        previews.topMargin = dp(12);
        card.addView(strip, previews);
        action = theme.button("", () -> {
            if (select == null || current == null) return;
            select.invoke(selected < 0 ? FlowCollection.withSettings(current)
                    : FlowCollection.ALL[selected].design);
        });
        action.setBackground(theme.touch(Color.TRANSPARENT, 18));
        action.setTextColor(theme.accent);
        action.setVisibility(GONE);
        card.addView(action, new LayoutParams(MATCH, WRAP));

        TextView patterns = heading(str("Patrones", "Patterns"));
        patterns.setPadding(dp(4), dp(16), dp(4), 0);
        addView(patterns, new LayoutParams(MATCH, WRAP));
    }

    private TextView heading(String text) {
        TextView heading = theme.text(text, 17, theme.ink, true);
        if (android.os.Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        return heading;
    }

    private String str(String spanish, String english) { return es ? spanish : english; }
    private int dp(float d) { return theme.dp(d); }

    private void toggleGrid() {
        expanded = !expanded;
        toggle.setText(expanded ? str("Ver fila", "Carousel") : str("Ver todas", "View all"));
        grid.requestLayout();
        strip.post(() -> {
            if (expanded || selected < 0) strip.scrollTo(0, 0);
            else reveal();
            start();
        });
    }

    private void reveal() {
        if (selected < 0 || expanded) return;
        View tile = tiles[selected];
        int x = strip.getScrollX();
        if (tile.getLeft() < x) strip.scrollTo(tile.getLeft(), 0);
        else if (tile.getRight() > x + strip.getWidth()) strip.scrollTo(tile.getRight() - strip.getWidth(), 0);
    }

    /** In the grid each row uses the full available width, with the same gap as Patterns. */
    private final class Grid extends ViewGroup {
        int availableWidth, columns, width, height;
        final int gap = dp(12);

        Grid(Context c) { super(c); }

        @Override protected void onMeasure(int w, int h) {
            int min = Math.round(dp(104) * Math.min(1.45f, getResources().getConfiguration().fontScale));
            columns = expanded ? Math.max(1, Math.min(3, (availableWidth + gap) / (min + gap))) : tiles.length;
            width = expanded ? Math.max(1, (availableWidth + gap) / columns - gap) : Math.max(dp(116), min);
            height = Math.round(width * 4 / 3f);
            int rows = (tiles.length + columns - 1) / columns;
            for (Tile tile : tiles) {
                tile.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
            }
            setMeasuredDimension(expanded ? availableWidth : columns * (width + gap) - gap,
                    rows * (height + gap) - gap);
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
            for (int i = 0; i < tiles.length; i++) {
                int x = (i % columns) * (width + gap);
                if (rtl) x = getWidth() - width - x;
                int y = (i / columns) * (height + gap);
                tiles[i].layout(x, y, x + width, y + height);
            }
        }
    }

    private boolean available() {
        return isAttachedToWindow() && hasWindowFocus() && getWindowVisibility() == VISIBLE
                && isShown() && strip.getLocalVisibleRect(visibleBounds);
    }

    private boolean motionAllowed() {
        PowerManager pm = getContext().getSystemService(PowerManager.class);
        return ValueAnimator.areAnimatorsEnabled() && (pm == null || !pm.isPowerSaveMode());
    }

    private void start() {
        stop();
        scrolling = false;
        if (!available()) return;
        boolean allow = motionAllowed();
        replay.setVisibility(allow ? VISIBLE : GONE);
        started = SystemClock.uptimeMillis() - (allow ? 0 : DURATION);
        advance();
    }

    private void advance() {
        if (scrolling || !available()) return;
        long elapsed = SystemClock.uptimeMillis() - started;
        if (elapsed < DURATION && !motionAllowed()) {
            replay.setVisibility(GONE);
            elapsed = DURATION;
        }
        int moving = 0;
        // Prioritize the selected design even when the grid shows more than four.
        for (int i = 0; i < tiles.length; i++) {
            Tile tile = tiles[(Math.max(0, selected) + i) % tiles.length];
            if (tile.getRight() <= strip.getScrollX() || tile.getLeft() >= strip.getScrollX() + strip.getWidth()
                    || !tile.getLocalVisibleRect(visibleBounds) || !tile.animates()) continue;
            tile.elapsed = (int) Math.min(elapsed, DURATION);
            tile.invalidate();
            if (++moving == 4) break;
        }
        if (elapsed < DURATION && moving > 0) postDelayed(frame, INTERVAL);
    }

    private void stop() {
        removeCallbacks(begin);
        removeCallbacks(frame);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        post(begin);
    }

    @Override protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        stop();
        if (focus) post(begin);
    }

    private final class Tile extends FrameLayout {
        private final FlowCollection entry;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint shade = new Paint();
        private final int radius = dp(16);
        private Page page;
        private Design design;
        private int elapsed = DURATION;

        Tile(Context c, FlowCollection value) {
            super(c);
            entry = value;
            show(value.design);
            setFocusable(true);
            setWillNotDraw(false);
            setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline outline) {
                    outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius);
                }
            });
            setClipToOutline(true);
            TextView caption = theme.text(value.name, 15, Color.WHITE, true);
            caption.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            caption.setGravity(Gravity.CENTER);
            caption.setSingleLine();
            caption.setAutoSizeTextTypeUniformWithConfiguration(11, 15, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            caption.setPadding(dp(6), dp(8), dp(6), dp(13));
            addView(caption, new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM));
        }

        void show(Design next) {
            if (next.equals(design)) return;
            design = next;
            page = null;
            elapsed = DURATION;
            Motion mode = next.getMotion();
            String motion = !animates() ? str("Fijo", "Still") : mode == Motion.INTERACTIVE
                    ? str("Al tocar", "On touch") : str("Dinámico", "Dynamic");
            setContentDescription(entry.name + ", " + motion);
            invalidate();
        }

        boolean animates() {
            return design.getMotion() != Motion.STATIC && design.getMovement() > 0 && design.getOpacity() > 0;
        }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName(RadioButton.class.getName());
            info.setCheckable(true);
            info.setChecked(isSelected());
        }

        @Override protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            super.onSizeChanged(w, h, oldW, oldH);
            shade.setShader(new LinearGradient(0, h * .5f, 0, h,
                    0x00080a19, 0xf0090b18, Shader.TileMode.CLAMP));
        }

        @Override protected void onDraw(Canvas c) {
            if (page == null) page = new Page(PREVIEW, design);
            int w = getWidth(), h = getHeight();
            if (!design.getGradient()) {
                c.drawColor(theme.segment);
                if (photo != null && !photo.isRecycled()) {
                    int saved = c.save();
                    float zoom = Math.max(w / (float) photo.getWidth(), h / (float) photo.getHeight());
                    c.translate((w - photo.getWidth() * zoom) / 2, (h - photo.getHeight() * zoom) / 2);
                    c.scale(zoom, zoom);
                    c.drawBitmap(photo, 0, 0, null);
                    c.restoreToCount(saved);
                }
            }
            int save = c.save();
            float scale = Math.max(w / 360f, h / 640f);
            c.translate((w - 360 * scale) / 2, (h - 640 * scale) / 2);
            c.scale(scale, scale);
            Pulse pulse = animates() && elapsed < 1200 ? PULSES[elapsed / 48] : null;
            page.draw(c, elapsed / 520f, pulse);
            c.restoreToCount(save);
            c.drawRect(0, 0, w, h, shade);
            if (isPressed()) c.drawColor(0x3cffffff);
            if (isSelected() || isFocused()) {
                float inset = dp(2);
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(isSelected() ? theme.accent : Color.WHITE);
                paint.setStrokeWidth(dp(4));
                c.drawRoundRect(inset, inset, w-inset, h-inset, radius-inset, radius-inset, paint);
                paint.setColor(Color.WHITE);
                paint.setStrokeWidth(dp(1));
                c.drawRoundRect(2*inset, 2*inset, w-2*inset, h-2*inset, radius-2*inset, radius-2*inset, paint);
            }
            if (isSelected()) {
                float x = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? dp(21) : w - dp(21);
                float y = dp(21);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(theme.accent);
                c.drawCircle(x, y, dp(12), paint);
                paint.setStrokeWidth(dp(2));
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setColor(theme.onAccent);
                c.drawLine(x-dp(5),y,x-dp(1),y+dp(4),paint);
                c.drawLine(x-dp(1),y+dp(4),x+dp(5),y-dp(4),paint);
            }
        }
    }
}
