package app.lawnchair.personal;

import app.lawnchair.studio.Scene;
import app.lawnchair.studio.Target;
import java.util.ArrayList;
import java.util.List;

/** The dock paints its own surface. Only desktop items shape the artwork underneath. */
public final class WallpaperTargets {
    private WallpaperTargets() {}

    public static Scene select(Scene scene) {
        List<Target> items = scene.getTargets();
        ArrayList<Target> desktop = null;
        for (int i = 0, n = items.size(); i < n; i++) {
            Target item = items.get(i);
            if (item.getInDock()) {
                if (desktop == null) {
                    desktop = new ArrayList<>(n - 1);
                    for (int j = 0; j < i; j++) desktop.add(items.get(j));
                }
            } else if (desktop != null) {
                desktop.add(item);
            }
        }
        return desktop == null ? scene
                : new Scene(scene.getWidth(), scene.getHeight(), scene.getPage(), desktop);
    }
}
