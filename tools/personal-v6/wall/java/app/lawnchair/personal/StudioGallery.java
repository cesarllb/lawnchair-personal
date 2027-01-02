package app.lawnchair.personal;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Collections;

import app.lawnchair.studio.Design;
import app.lawnchair.studio.Motion;
import app.lawnchair.studio.Page;
import app.lawnchair.studio.Pulse;
import app.lawnchair.studio.Scene;
import kotlin.Unit;
import kotlin.jvm.functions.Function1;

/** A native shelf in Studio's scrollable Styles column. Taps update the same
 * draft as the regular patterns, leaving Apply, tune, export and cancel intact. */
public final class StudioGallery extends LinearLayout {
    private static final int WRAP = LayoutParams.WRAP_CONTENT, MATCH = LayoutParams.MATCH_PARENT;
    private static final int DURATION = 2600, INTERVAL = 48;
    private static final Scene PREVIEW = new Scene(360, 640, 0, Collections.emptyList());
    private static final Pulse[] PULSES = new Pulse[25];
    static {
        for (int i = 0; i < PULSES.length; i++) {
            PULSES[i] = new Pulse(157, 304, i / (float) (PULSES.length - 1));
        }
    }

    private Function1<Design, Unit> select;
    private final boolean es;
    private final int accent;
    private final TextView replay;
    private final HorizontalScrollView strip;
    private final Tile[] tiles = new Tile[FlowCollection.ALL.length];
    private final Rect visibleBounds = new Rect();
    private final Runnable begin = this::start;
    private final Runnable frame = this::advance;
    private long started;
    private boolean first = true;
    private boolean scrolling;

    public static Function1<Context, View> factory() {
        return StudioGallery::new;
    }

    public static Function1<View, Unit> bind(Design current, Function1<Design, Unit> update) {
        return view -> {
            StudioGallery row = (StudioGallery) view;
            row.select = update;
            int selected = FlowCollection.selected(current);
            for (int i = 0; i < row.tiles.length; i++) row.tiles[i].setSelected(i == selected);
            if (row.first && selected > 0) row.post(() -> row.reveal(selected));
            row.first = false;
            return Unit.INSTANCE;
        };
    }

    private StudioGallery(Context context) {
        super(context);
        Configuration config = getResources().getConfiguration();
        es = "es".equals(config.getLocales().get(0).getLanguage());
        boolean dark = (config.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        accent = dark ? 0xffd6c7ff : 0xff58408e;
        setOrientation(VERTICAL);
        LinearLayout top = new LinearLayout(context);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView heading = label(es ? "Colección Flow" : "Flow collection", 17, true);
        if (android.os.Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        top.addView(heading, new LayoutParams(0, WRAP, 1));
        replay = label(es ? "Repetir" : "Replay", 14, true);
        replay.setGravity(Gravity.CENTER);
        replay.setMinHeight(dp(48));
        replay.setMinWidth(dp(72));
        replay.setTextColor(accent);
        replay.setOnClickListener(v -> start());
        top.addView(replay, new LayoutParams(WRAP, WRAP));
        addView(top, new LayoutParams(MATCH, WRAP));

        strip = new HorizontalScrollView(context);
        strip.setHorizontalScrollBarEnabled(false);
        strip.setOverScrollMode(OVER_SCROLL_NEVER);
        LinearLayout content = new LinearLayout(context);
        strip.addView(content, new HorizontalScrollView.LayoutParams(WRAP, WRAP));
        for (int i = 0; i < tiles.length; i++) {
            int index = i;
            Tile tile = new Tile(context, FlowCollection.ALL[i]);
            tile.setOnClickListener(v -> {
                if (select != null) select.invoke(FlowCollection.ALL[index].design);
                reveal(index);
                start();
            });
            LayoutParams lp = new LayoutParams(dp(118), dp(162));
            if (i > 0) lp.setMarginStart(dp(10));
            content.addView(tiles[i] = tile, lp);
        }
        strip.setOnScrollChangeListener((v, x, y, oldX, oldY) -> {
            if (x == oldX) return;
            scrolling = true;
            removeCallbacks(frame);
            removeCallbacks(begin);
            postDelayed(begin, 160);
        });
        addView(strip, new LayoutParams(MATCH, WRAP));
        TextView hint = label(es ? "Elige un fondo y toca Aplicar. Puedes cambiarlo en Ajustar."
                : "Choose a design and tap Apply. Customize it in Adjust.", 13, false);
        hint.setPadding(0, dp(9), 0, dp(10));
        hint.setAlpha(.78f);
        addView(hint, new LayoutParams(MATCH, WRAP));
        addView(label(es ? "Patrones" : "Patterns", 17, true), new LayoutParams(MATCH, WRAP));
    }

    private TextView label(String value, int size, boolean bold) {
        TextView text = new TextView(getContext());
        text.setText(value);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        if (bold) text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return text;
    }

    private void reveal(int i) {
        View tile = tiles[i];
        int x = strip.getScrollX();
        if (tile.getLeft() < x) strip.smoothScrollTo(tile.getLeft(), 0);
        else if (tile.getRight() > x + strip.getWidth()) strip.smoothScrollTo(tile.getRight() - strip.getWidth(), 0);
    }

    private int dp(float d) { return Math.round(d * getResources().getDisplayMetrics().density); }

    private boolean available() {
        return isAttachedToWindow() && hasWindowFocus() && getWindowVisibility() == VISIBLE
                && isShown() && strip.getLocalVisibleRect(visibleBounds);
    }

    private void start() {
        removeCallbacks(frame);
        removeCallbacks(begin);
        scrolling = false;
        if (!available()) return;
        PowerManager pm = getContext().getSystemService(PowerManager.class);
        boolean allow = ValueAnimator.areAnimatorsEnabled() && (pm == null || !pm.isPowerSaveMode());
        replay.setVisibility(allow ? VISIBLE : INVISIBLE);
        started = SystemClock.uptimeMillis() - (allow ? 0 : DURATION);
        advance();
    }

    private void advance() {
        if (scrolling || !available()) return;
        long elapsed = SystemClock.uptimeMillis() - started;
        boolean visible = false;
        for (Tile tile : tiles) {
            if (tile.getRight() <= strip.getScrollX() || tile.getLeft() >= strip.getScrollX() + strip.getWidth()) continue;
            visible = true;
            tile.elapsed = (int) Math.min(elapsed, DURATION);
            tile.invalidate();
        }
        if (elapsed < DURATION && visible) postDelayed(frame, INTERVAL);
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

    private final class Tile extends View {
        private final FlowCollection entry;
        private final String motion;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shadow = new Paint();
        private final int radius = dp(19);
        private Page page;
        private int elapsed = DURATION;

        Tile(Context context, FlowCollection value) {
            super(context);
            entry = value;
            Motion mode = value.design.getMotion();
            motion = mode == Motion.STATIC ? (es ? "Fijo" : "Still") :
                    mode == Motion.INTERACTIVE ? (es ? "Al tocar" : "On touch") : (es ? "Dinámico" : "Dynamic");
            setContentDescription(value.name + ", " + motion);
            setFocusable(true);
            setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline outline) {
                    outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius);
                }
            });
            setClipToOutline(true);
        }

        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            shadow.setShader(new LinearGradient(0, h * .42f, 0, h,
                    0x00080a19, 0xea090b18, Shader.TileMode.CLAMP));
        }

        @Override protected void onDraw(Canvas c) {
            if (page == null) page = new Page(PREVIEW, entry.design);
            int w = getWidth(), h = getHeight();
            int save = c.save();
            // A short camera move shows the static sample without changing its mode.
            boolean still = entry.design.getMotion() == Motion.STATIC;
            float zoom = still ? 1 + .10f * (1 - elapsed / (float) DURATION) : 1;
            float scale = Math.max(w / 360f, h / 640f) * zoom;
            c.translate((w - 360 * scale) / 2, (h - 640 * scale) / 2);
            c.scale(scale, scale);
            Pulse pulse = !still && elapsed < 1200 ? PULSES[elapsed / 48] : null;
            page.draw(c, elapsed / 520f, pulse);
            c.restoreToCount(save);
            c.drawRect(0, 0, w, h, shadow);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            paint.setTextSize(dp(16));
            paint.setFakeBoldText(true);
            c.drawText(entry.name, dp(12), h - dp(29), paint);
            paint.setTextSize(dp(12));
            paint.setFakeBoldText(false);
            paint.setColor(0xffe3e3f0);
            c.drawText(motion, dp(12), h - dp(12), paint);
            if (isSelected() || isFocused()) {
                paint.setColor(isSelected() ? 0xffebdfff : Color.WHITE);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(3));
                float inset = dp(1.5f);
                c.drawRoundRect(inset, inset, w-inset, h-inset, radius-inset, radius-inset, paint);
            }
            if (isSelected()) {
                float x = w - dp(20), y = dp(20);
                paint.setStyle(Paint.Style.FILL);
                c.drawCircle(x, y, dp(11), paint);
                paint.setStrokeWidth(dp(2));
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setColor(0xff291d49);
                c.drawLine(x-dp(4),y,x-dp(1),y+dp(3),paint);
                c.drawLine(x-dp(1),y+dp(3),x+dp(4),y-dp(3),paint);
            }
        }
    }
}
