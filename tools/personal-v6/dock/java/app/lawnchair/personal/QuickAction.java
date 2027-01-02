package app.lawnchair.personal;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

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
        APP("Aplicación", "App"),
        SHORTCUT("Acceso del sistema", "System shortcut"),
        GOOGLE("Google", "Google"),
        CONTROLS("Controles del sistema", "System controls");

        final String es, en;

        Kind(String es, String en) {
            this.es = es;
            this.en = en;
        }

        String label(boolean spanish) {
            return spanish ? es : en;
        }
    }

    /** Independent from Kind so changing a symbol never replaces an app or widget. */
    enum Icon {
        AUTO("Automático", "Automatic"),
        STAR("Estrella", "Star"), HEART("Corazón", "Heart"), BOLT("Rayo", "Bolt"), MOON("Luna", "Moon"),
        SUN("Sol", "Sun"), MUSIC("Música", "Music"), CAMERA("Cámara", "Camera"), PHOTOS("Fotos", "Photos"),
        CHAT("Chat", "Chat"), MAIL("Correo", "Mail"), PHONE("Teléfono", "Phone"), PIN("Lugar", "Location"),
        HOME("Casa", "Home"), CLOCK("Reloj", "Clock"), CALENDAR("Calendario", "Calendar"),
        SETTINGS("Ajustes", "Settings");

        final String es, en;
        Icon(String es, String en) { this.es = es; this.en = en; }
        String label(boolean spanish) { return spanish ? es : en; }

        static Icon decode(String value) {
            if (value != null) {
                try { return valueOf(value); } catch (IllegalArgumentException unknown) {}
            }
            return AUTO;
        }
    }

    static final int SLOTS = 8;
    // Keep v7.7's four logical IDs and their widget hosts. Google used to
    // be outside the editable bar, so it gets the first unused logical ID.
    private static final Kind[] DEFAULTS = {Kind.APPS, Kind.CAMERA, Kind.WIDGETS, Kind.ADD,
            Kind.GOOGLE, Kind.ADD, Kind.ADD, Kind.ADD};

    final Kind kind;
    final long serial;
    final String component;
    final String packageName, shortcutId;

    private QuickAction(Kind kind, long serial, String component, String packageName, String shortcutId) {
        this.kind = kind;
        this.serial = serial;
        this.component = component;
        this.packageName = packageName;
        this.shortcutId = shortcutId;
    }

    static QuickAction of(Kind kind) {
        if (kind == Kind.APP || kind == Kind.SHORTCUT) throw new IllegalArgumentException("Missing target");
        return new QuickAction(kind, -1, null, null, null);
    }

    static QuickAction app(long serial, String component) {
        if (serial < 0 || component == null || component.indexOf('/') <= 0 || component.endsWith("/")) {
            throw new IllegalArgumentException("Invalid app shortcut");
        }
        return new QuickAction(Kind.APP, serial, component, null, null);
    }

    static QuickAction shortcut(long serial, String pkg, String id) {
        if (serial < 0 || pkg == null || pkg.isEmpty() || pkg.contains(":") || pkg.contains("/")
                || id == null || id.isEmpty()) throw new IllegalArgumentException("Invalid shortcut");
        return new QuickAction(Kind.SHORTCUT, serial, null, pkg, id);
    }

    String encode() {
        // IDs are opaque, may contain separators or characters that cannot go in preferences XML.
        if (kind == Kind.SHORTCUT) return "SHORTCUT:" + serial + ":" + packageName + ":"
                + Base64.getUrlEncoder().withoutPadding().encodeToString(shortcutId.getBytes(StandardCharsets.UTF_8));
        return kind == Kind.APP ? "APP:" + serial + ":" + component : kind.name();
    }

    static QuickAction decode(int slot, String value) {
        if (value == null) return of(DEFAULTS[slot]);
        try {
            if (value.startsWith("SHORTCUT:")) {
                String[] parts = value.split(":", 4);
                if (parts.length != 4) return of(Kind.ADD);
                String id = new String(Base64.getUrlDecoder().decode(parts[3]), StandardCharsets.UTF_8);
                QuickAction shortcut = shortcut(Long.parseLong(parts[1]), parts[2], id);
                return shortcut.encode().equals(value) ? shortcut : of(Kind.ADD);
            }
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
