package app.lawnchair.personal;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.graphics.Rect;
import android.view.View;
import android.view.animation.PathInterpolator;
import com.android.launcher3.folder.FolderIcon;
import com.android.launcher3.views.BaseDragLayer;

/** Motion for previews that cannot be represented by the native four-icon reveal. */
public final class FolderMotion {
    private static final PathInterpolator OPEN = new PathInterpolator(.20f, 0, 0, 1);
    private static final PathInterpolator CLOSE = new PathInterpolator(.30f, 0, .20f, 1);
    private float openness;
    private boolean custom;
    private int entrance;

    public boolean custom() {
        return custom;
    }

    // Always preserve aspect ratio. The final silhouette, including its page
    // and badges, comes from the actual preview underneath the shrinking panel.
    static float scale(float width, float height, float targetWidth, float targetHeight) {
        if (width <= 0 || height <= 0 || targetWidth <= 0 || targetHeight <= 0) return 1;
        return Math.min(.96f, Math.min(targetWidth / width, targetHeight / height));
    }

    static float smooth(float value, float start, float end) {
        float t = Math.max(0, Math.min(1, (value - start) / (end - start)));
        return t * t * (3 - 2 * t);
    }

    public AnimatorSet create(View panel, FolderIcon icon, int shelf, boolean opening) {
        if (opening) {
            // Keep the same animation family if items are dragged out or a
            // widget is collapsed while the folder is open.
            entrance = icon == null || icon.mInfo == null ? 0 : FolderPresentation.entrance(icon.mInfo);
            custom = icon != null && icon.mInfo != null
                    && (icon.mInfo.container == -100 || icon.mInfo.container == -101)
                    && (entrance != 0 || shelf > 0 || icon.isExpandedFolder() || icon.hasConfiguredVerticalIconSwipeGesture()
                        || icon.mInfo.getContents().size() > 4);
            openness = 0;
        }
        if (!custom || icon == null || !(panel.getLayoutParams() instanceof BaseDragLayer.LayoutParams)) {
            return null;
        }
        BaseDragLayer.LayoutParams lp = (BaseDragLayer.LayoutParams) panel.getLayoutParams();
        Rect box = new Rect();
        Rect plate = new Rect();
        float factor = 0;
        if (icon.isAttachedToWindow() && panel.getParent() instanceof BaseDragLayer
                && panel.getRootView() == icon.getRootView()) {
            factor = ((BaseDragLayer) panel.getParent()).getDescendantRectRelativeToSelf(icon, box);
            icon.getStudioBounds(plate);
        }
        // The folder has its final layout parameters before the first layout.
        // Missing or detached anchors (e.g. a removed page) just fade in place.
        boolean anchored = entrance == 0 && factor > 0 && !plate.isEmpty() && lp.width > 0 && lp.height > 0;
        float dx = anchored ? box.left + plate.exactCenterX() * factor - lp.x - lp.width * .5f : 0;
        float dy = entrance == FolderPresentation.RISE ? lp.height * .13f : anchored ? box.top + plate.exactCenterY() * factor - lp.y - lp.height * .5f : 0;
        float small = anchored ? scale(lp.width, lp.height, plate.width() * factor, plate.height() * factor) : 1;
        float pivotX = panel.getPivotX(), pivotY = panel.getPivotY();
        float x = panel.getTranslationX(), y = panel.getTranslationY();
        float alpha = panel.getAlpha();
        float start = openness, finish = opening ? 1 : 0;
        ValueAnimator timeline = ValueAnimator.ofFloat(0, 1);
        timeline.setInterpolator(opening ? OPEN : CLOSE);
        timeline.setDuration(opening ? 260 : Math.round(215 * Math.sqrt(start)));
        timeline.addUpdateListener(animation -> {
            // The same progress drives both directions, so Back during entry
            // continues from the last frame without flashing the open panel.
            openness = start + (finish - start) * animation.getAnimatedFraction();
            float s = small + (1 - small) * openness;
            panel.setPivotX(lp.width * .5f);
            panel.setPivotY(lp.height * .5f);
            panel.setTranslationX(dx + (x - dx) * openness);
            panel.setTranslationY(dy + (y - dy) * openness);
            panel.setScaleX(s);
            panel.setScaleY(s);
            panel.setAlpha(alpha * smooth(openness, .025f, entrance == 0 ? .46f : 1f));
            int fade = Math.round(255 * smooth(openness, .08f, .55f));
            if (icon.previewFade != fade) {
                icon.previewFade = fade;
                icon.invalidate();
            }
            if (!icon.getIconVisible() && fade < 255) icon.setIconVisible(true);
        });
        AnimatorSet group = new AnimatorSet();
        group.play(timeline);
        group.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                // Android invokes this on cancel too, before the stock Folder
                // listeners run closeComplete or prepare the reverse motion.
                panel.setScaleX(1);
                panel.setScaleY(1);
                panel.setTranslationX(x);
                panel.setTranslationY(y);
                panel.setPivotX(pivotX);
                panel.setPivotY(pivotY);
                panel.setAlpha(alpha);
                // Translation and scale alone can reuse a display list recorded
                // during the reveal. Re-record once at the settled coordinates.
                if (opening) panel.invalidate();
                icon.previewFade = opening ? 255 : 0;
                icon.setIconVisible(!opening);
            }
        });
        return group;
    }
}
