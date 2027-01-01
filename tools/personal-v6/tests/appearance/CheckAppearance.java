package app.lawnchair.personal;

import android.content.Context;
import java.util.HashMap;
import java.util.Map;

public class CheckAppearance {
    public static void main(String[] args) {
        Context fresh = new Context();
        DockStyle first = new DockStyle(fresh);
        assert !first.enabled() && first.floating() && first.tint() == 60;
        first.enable(true);
        assert first.enabled() && !first.blur();

        int cases = 0;
        for (boolean nativeOn : new boolean[]{false, true})
        for (boolean margin : new boolean[]{false, true})
        for (int mode = 0; mode <= 2; mode++)
        for (int tint : new int[]{0, 51, 100})
        for (boolean previewFirst : new boolean[]{false, true}) {
            Context c = new Context();
            c.legacy.data.put("pref_hotseatBG", nativeOn);
            c.legacy.data.put("pref_hotseatBGTransparency", 35f);
            c.legacy.data.put("pref_hotseatBGVRinsetBottom", margin ? 12f : 0f);
            Map<String,Object> legacy = new HashMap<>(c.legacy.data);
            c.fx.edit().putInt("dock", mode).putInt("dock_tint", tint)
                    .putInt("dock_radius", 43).putInt("drawer", 2).putInt("home_tint", 27).apply();
            if (!previewFirst) DockStyle.migrate(c, nativeOn ? 1 : 0, 35);
            DockStyle s = new DockStyle(c);
            assert s.enabled() == (mode != 0 || nativeOn);
            assert s.blur() == (mode == 2);
            assert s.floating() == (!s.enabled() || margin);
            assert s.tint() == (mode == 0 ? 35 : tint);
            assert s.strength() == 43;
            s.enable(true);
            s.blur(true);
            s.strength(33);
            s.tint(0);
            s.floating(true);
            assert s.blur() && s.floating() && s.tint() == 0 && s.strength() == 33;
            s.enable(false);
            s.blur(false);  // A stale animation callback cannot re-enable a hidden background.
            DockStyle.migrate(c, 1, 100);
            s = new DockStyle(c);
            assert !s.enabled() && s.blur() && c.fx.getInt("dock", -1) == 0;
            s.enable(true);
            assert s.blur() && s.strength() == 33 && s.tint() == 0;
            s.floating(false);
            s.tint(110);
            s.strength(-10);
            s.blur(false);
            s = new DockStyle(c);
            assert s.enabled() && !s.blur() && !s.floating() && s.tint() == 100 && s.strength() == 1;
            int revision = c.fx.getInt("revision", 0);
            s.tint(100);
            s.floating(false);
            s.blur(false);
            assert revision == c.fx.getInt("revision", 0);
            assert c.fx.getInt("drawer", 0) == 2 && c.fx.getInt("home_tint", 0) == 27;
            assert c.legacy.data.equals(legacy);
            cases++;
        }
        System.out.println(cases + " migration, persistence and editor scenarios passed");
    }
}
