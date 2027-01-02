package app.lawnchair.personal;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.DisplayMetrics;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import com.android.launcher3.folder.Folder;

/** Size a launcher preview to its actual hotseat. Keep the original icon layout and
 * insets, but never paint a second workspace or its widgets behind the dock. */
public final class DockSample extends FrameLayout {
    private final View preview;
    private final Drawable wallpaper;
    private final int dockId;
    private final Rect origin = new Rect();
    private int screenHeight;
    private float scale;
    private boolean ready;

    public DockSample(Context context, View preview, Drawable wallpaper, int dockId) {
        super(context);
        this.preview = preview;
        this.dockId = dockId;
        Drawable.ConstantState state = wallpaper == null ? null : wallpaper.getConstantState();
        this.wallpaper = state == null ? wallpaper : state.newDrawable(getResources()).mutate();
        setWillNotDraw(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(),
                        16 * getResources().getDisplayMetrics().density);
            }
        });
        setClipToOutline(true);
        if (preview != null) {
            preview.setPivotX(0);
            preview.setPivotY(0);
            addView(preview);
        }
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) { return true; }

    // SurfaceEffects samples the full wallpaper. In this editor use coordinates
    // inside the unscaled preview, independent of the scroll offset in Settings.
    public static View wallpaperRoot(View view) {
        View child = view;
        while (child.getParent() instanceof View) {
            if (child.getParent() instanceof DockSample) return child;
            child = (View) child.getParent();
        }
        return view.getRootView();
    }

    public static void wallpaperOffset(View view, View root, int[] offset) {
        if (root.getParent() instanceof DockSample && root instanceof ViewGroup) {
            Rect bounds = ((DockSample) root.getParent()).origin;
            bounds.setEmpty();
            ((ViewGroup) root).offsetDescendantRectToMyCoords(view, bounds);
            offset[0] = bounds.left;
            offset[1] = bounds.top;
        } else if (view instanceof Folder && view.getParent() instanceof View
                && (view.getScaleX() != 1f || view.getScaleY() != 1f)) {
            // The blur fills the full local bounds. The first display list can be
            // recorded while the folder is still scaled over its workspace icon.
            // Sample at the laid-out position, then let Android transform the
            // panel and wallpaper together. Keep window insets and parent scroll.
            View parent = (View) view.getParent();
            parent.getLocationInWindow(offset);
            offset[0] += view.getLeft() - parent.getScrollX();
            offset[1] += view.getTop() - parent.getScrollY();
        } else {
            view.getLocationInWindow(offset);
        }
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int width = resolveSize(dm.widthPixels, widthSpec);
        int screenWidth = dm.widthPixels;
        screenHeight = dm.heightPixels;
        View dock = preview == null ? null : preview.findViewById(dockId);
        if (dock != null) {
            // LauncherPreviewView adds one asynchronous renderer with exact
            // pixel layout params. Its profile can differ in multi-window.
            View child = dock;
            while (child.getParent() instanceof ViewGroup && child.getParent() != preview) {
                ViewGroup parent = (ViewGroup) child.getParent();
                for (int i = 0; i < parent.getChildCount(); i++) {
                    View sibling = parent.getChildAt(i);
                    if (sibling != child) sibling.setVisibility(INVISIBLE);
                }
                child = parent;
            }
            ViewGroup.LayoutParams lp = child.getLayoutParams();
            if (lp != null && lp.width > 0 && lp.height > 0) {
                screenWidth = lp.width;
                screenHeight = lp.height;
            }
        }
        if (preview != null) {
            preview.measure(MeasureSpec.makeMeasureSpec(screenWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(screenHeight, MeasureSpec.EXACTLY));
        }
        ready = dock != null && dock.getMeasuredHeight() > 0;
        scale = width / (float) Math.max(1, screenWidth);
        int dockHeight = ready ? dock.getMeasuredHeight() : Math.round(100 * dm.density);
        setMeasuredDimension(width, resolveSize(Math.round(scale * (dockHeight + 12 * dm.density)), heightSpec));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        if (preview == null) return;
        preview.layout(0, 0, preview.getMeasuredWidth(), preview.getMeasuredHeight());
        preview.setScaleX(scale);
        preview.setScaleY(scale);
        preview.setTranslationY(getHeight() - Math.round(screenHeight * scale));
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.drawColor(0xff585667);
        if (wallpaper == null) return;
        int w = wallpaper.getIntrinsicWidth(), h = wallpaper.getIntrinsicHeight();
        int fullHeight = Math.round(screenHeight * scale);
        int width = getWidth();
        if (w > 0 && h > 0) {
            float cover = Math.max(width / (float) w, fullHeight / (float) h);
            width = Math.round(w * cover);
            fullHeight = Math.round((h * cover + fullHeight) * .5f);
        }
        int left = (getWidth() - width) / 2;
        wallpaper.setBounds(left, getHeight() - fullHeight, left + width,
                getHeight() + fullHeight - Math.round(screenHeight * scale));
        wallpaper.draw(canvas);
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        if (ready) super.dispatchDraw(canvas);
    }
}
