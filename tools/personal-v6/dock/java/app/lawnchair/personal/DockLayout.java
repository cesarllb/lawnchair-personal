package app.lawnchair.personal;

import app.lawnchair.preferences.PreferenceAdapter;

/** The gallery and dialog edit copies. Only a preset tap or Save writes to Lawnchair. */
final class DockLayout {
    boolean floating;
    float radius, space, indicator;
    int left, top, right, bottom;

    enum Preset {
        CAPSULE("Cápsula", "Capsule", 100, 1f),
        ISLAND("Isla", "Island", 32, 1.2f),
        COMPACT("Compacto", "Compact", 20, .6f),
        PANEL("Panel", "Panel", 32, .8f);

        final String spanish, english;
        final float radius, space;

        Preset(String spanish, String english, float radius, float space) {
            this.spanish = spanish;
            this.english = english;
            this.radius = radius;
            this.space = space;
        }

        DockLayout layout(float density) {
            DockLayout value = new DockLayout();
            value.floating = this != PANEL;
            value.radius = radius;
            value.space = space;
            if (this == COMPACT) {
                // The four pre-existing Lawnchair insets are physical pixels.
                value.left = value.right = Math.min(100, Math.round(4 * density));
                value.top = value.bottom = Math.min(100, Math.round(2 * density));
            }
            return value;
        }
    }

    boolean samePlate(DockLayout other) {
        return floating == other.floating && Math.abs(radius - other.radius) < .001f
                && left == other.left && top == other.top && right == other.right && bottom == other.bottom;
    }

    boolean matches(DockLayout other) {
        return samePlate(other) && Math.abs(space - other.space) < .001f;
    }

    /** The enabled adapter is also the master switch in the background tab. */
    static final class Settings {
        final PreferenceAdapter<Boolean> enabled, floating;
        private final PreferenceAdapter<Float> radius, space, indicator;
        private final PreferenceAdapter<Integer> left, top, right, bottom;

        Settings(PreferenceAdapter<Boolean> enabled, PreferenceAdapter<Boolean> floating,
                PreferenceAdapter<Float> radius, PreferenceAdapter<Integer> left,
                PreferenceAdapter<Integer> top, PreferenceAdapter<Integer> right,
                PreferenceAdapter<Integer> bottom, PreferenceAdapter<Float> space,
                PreferenceAdapter<Float> indicator) {
            this.enabled = enabled;
            this.floating = floating;
            this.radius = radius;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            this.space = space;
            this.indicator = indicator;
        }

        DockLayout read() {
            DockLayout copy = new DockLayout();
            copy.floating = floating.getState().getValue();
            copy.radius = radius.getState().getValue();
            copy.space = space.getState().getValue();
            copy.indicator = indicator.getState().getValue();
            copy.left = left.getState().getValue();
            copy.top = top.getState().getValue();
            copy.right = right.getState().getValue();
            copy.bottom = bottom.getState().getValue();
            return copy;
        }

        void apply(Preset preset, float density) {
            // A quick second tap can precede the first DataStore emission.
            // Send both float values again. Preserve the user's page indicator.
            commit(read(), preset.layout(density), true);
        }

        void save(DockLayout original, DockLayout draft) {
            commit(original, draft, false);
        }

        private void commit(DockLayout old, DockLayout value, boolean preset) {
            if (old.floating != value.floating) floating.onChange(value.floating);
            if (old.left != value.left) left.onChange(value.left);
            if (old.top != value.top) top.onChange(value.top);
            if (old.right != value.right) right.onChange(value.right);
            if (old.bottom != value.bottom) bottom.onChange(value.bottom);
            if (preset || old.radius != value.radius) radius.onChange(value.radius);
            if (preset || old.space != value.space) space.onChange(value.space);
            if (!preset && old.indicator != value.indicator) indicator.onChange(value.indicator);
            if ((preset || !old.samePlate(value)) && !enabled.getState().getValue()) enabled.onChange(true);
        }
    }
}
