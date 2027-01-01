package app.lawnchair.personal;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Path;
import app.lawnchair.qsb.LawnQsbLayout;
import app.lawnchair.ui.preferences.visual.SurfaceEffects;

/** Bind the shared button to Personal v6 search, dock editing and wallpaper effects. */
public final class PersonalSearchPill extends SearchPill {
    public PersonalSearchPill(Context context, int label, int edit, boolean interactive) {
        super(context, context.getString(label), context.getString(edit));
        if (interactive) {
            setOnClickListener(v -> LawnQsbLayout.activatePill(v.getContext(), false));
            setOnLongClickListener(v -> {
                LawnQsbLayout.activatePill(v.getContext(), true);
                return true;
            });
        } else {
            setFocusable(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
    }

    @Override protected int drawBackdrop(Canvas canvas, Path path) {
        int tint = SurfaceEffects.alpha(getContext(), "search", 134);
        if (tint < 255) SurfaceEffects.backdrop(this, canvas, "search", path);
        return tint;
    }
}
