package app.lawnchair.personal;

import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.UserHandle;
import android.util.Pair;

import app.lawnchair.hotseat.DockWidgets;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Compose one small, immutable-in-use preview on the existing dock icon worker. */
final class QuickDeck {
    private QuickDeck() {}

    static void load(Context context, int slot, QuickShortcuts.AppReceiver result) {
        DockWidgets widgets = DockWidgets.INSTANCE;
        QuickWidgetGroup group = new QuickWidgetGroup(widgets.prefs(context), slot);
        LauncherApps apps = context.getSystemService(LauncherApps.class);
        PackageManager pm = context.getPackageManager();
        Set<Pair<UserHandle, String>> seen = new HashSet<>();
        List<Drawable> icons = new ArrayList<>(3);
        StringBuilder names = new StringBuilder();
        for (int index : group.items()) {
            try {
                AppWidgetProviderInfo widget = widgets.info(context, group.key(index));
                if (widget == null || widget.provider == null) continue;
                String pkg = widget.provider.getPackageName();
                UserHandle user = widget.getProfile();
                if (!QuickSystem.active(context, apps, user)) continue;
                Pair<UserHandle, String> identity = Pair.create(user, pkg);
                if (seen.contains(identity)) continue;
                ApplicationInfo app = apps.getApplicationInfo(pkg, 0, user);
                if (!app.enabled || (app.flags & ApplicationInfo.FLAG_SUSPENDED) != 0) continue;
                // loadIcon(pm) may already have a profile badge. Apply the provider's
                // actual profile exactly once, including apps shared with personal.
                Drawable raw = app.icon != 0 ? app.loadUnbadgedIcon(pm) : widget.loadIcon(context, 0);
                if (raw == null) continue;
                Drawable badged = pm.getUserBadgedIcon(raw, user);
                CharSequence label = pm.getUserBadgedLabel(app.loadLabel(pm), user);
                if (badged == null || label == null) continue;
                seen.add(identity);
                if (names.length() > 0) names.append(" · ");
                names.append(label);
                icons.add(badged);
                if (icons.size() == 3) break;
            } catch (PackageManager.NameNotFoundException | RuntimeException removed) {
                // A missing or locked provider must not obscure the rest of the group.
            }
        }
        if (icons.isEmpty()) return;
        Drawable image = icons.get(0);
        if (icons.size() > 1) {
            try {
                image = stack(context, icons);
            } catch (RuntimeException invalidIcon) {
                // Keep the first accessible provider if another icon cannot be rasterized.
            }
        }
        result.loaded(names.toString(), image);
    }

    private static Drawable stack(Context c, List<Drawable> icons) {
        int side = Math.max(32, Math.min(256, Math.round(32 * c.getResources().getDisplayMetrics().density)));
        Bitmap bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        int size = Math.round(side * (icons.size() == 2 ? .74f : .65f));
        float step = (side - size - 2f) / (icons.size() - 1);
        Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        edge.setColor(0xff191b27);
        for (int i = icons.size() - 1; i >= 0; i--) {
            int mark = canvas.save();
            canvas.translate(1 + step * i, side - size - 1 - step * i);
            canvas.rotate(-8 + 16f * i / (icons.size() - 1), size * .5f, size * .5f);
            float pad = side * .035f;
            canvas.drawRoundRect(-pad, -pad, size + pad, size + pad, size * .42f, size * .42f, edge);
            Drawable child = icons.get(i);
            Rect old = child.copyBounds();
            try {
                child.setBounds(0, 0, size, size);
                child.draw(canvas);
            } finally {
                child.setBounds(old);
                canvas.restoreToCount(mark);
            }
        }
        return new BitmapDrawable(c.getResources(), bitmap);
    }
}
