package app.lawnchair.personal;

/** Stable values in the dock preferences. Widget groups live separately, keyed by slot. */
final class QuickAction {
    enum Kind {
        APPS("Buscar apps", "Search apps"),
        CAMERA("Cámara", "Camera"),
        WIDGETS("Grupo de widgets", "Widget group"),
        VOICE("Búsqueda por voz", "Voice search"),
        CLOCK("Alarmas", "Alarms"),
        CALENDAR("Calendario", "Calendar"),
        SETTINGS("Ajustes del sistema", "System settings"),
        ADD("Añadir acceso", "Add shortcut"),
        APP("Aplicación", "App");

        final String es, en;

        Kind(String es, String en) {
            this.es = es;
            this.en = en;
        }

        String label(boolean spanish) {
            return spanish ? es : en;
        }
    }

    static final int SLOTS = 4;
    private static final Kind[] DEFAULTS = {Kind.APPS, Kind.CAMERA, Kind.WIDGETS, Kind.ADD};

    final Kind kind;
    final long serial;
    final String component;

    private QuickAction(Kind kind, long serial, String component) {
        this.kind = kind;
        this.serial = serial;
        this.component = component;
    }

    static QuickAction of(Kind kind) {
        if (kind == Kind.APP) throw new IllegalArgumentException("Missing activity");
        return new QuickAction(kind, -1, null);
    }

    static QuickAction app(long serial, String component) {
        if (serial < 0 || component == null || component.indexOf('/') <= 0 || component.endsWith("/")) {
            throw new IllegalArgumentException("Invalid app shortcut");
        }
        return new QuickAction(Kind.APP, serial, component);
    }

    String encode() {
        return kind == Kind.APP ? "APP:" + serial + ":" + component : kind.name();
    }

    static QuickAction decode(int slot, String value) {
        if (value == null) return of(DEFAULTS[slot]);
        try {
            if (value.startsWith("APP:")) {
                int split = value.indexOf(':', 4);
                if (split > 4) return app(Long.parseLong(value.substring(4, split)), value.substring(split + 1));
            }
            return of(Kind.valueOf(value));
        } catch (IllegalArgumentException invalid) {
            return of(Kind.ADD);
        }
    }
}
