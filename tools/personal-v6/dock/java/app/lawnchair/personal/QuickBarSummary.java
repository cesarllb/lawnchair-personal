package app.lawnchair.personal;

/** Counts visible positions only, including any deliberately empty "+" buttons. */
final class QuickBarSummary {
    private QuickBarSummary() {}

    static String describe(QuickDraft draft, boolean es) {
        int slots = draft.count(), groups = 0, empty = 0;
        for (int i = 0; i < slots; i++) {
            QuickAction.Kind kind = draft.at(i).kind;
            if (kind == QuickAction.Kind.WIDGETS) groups++;
            if (kind == QuickAction.Kind.ADD) empty++;
        }
        String label = slots + (es ? slots == 1 ? " espacio" : " espacios" : slots == 1 ? " slot" : " slots");
        if (groups != 0) {
            return label + " · " + groups + (es
                    ? groups == 1 ? " grupo de widgets" : " grupos de widgets"
                    : groups == 1 ? " widget group" : " widget groups");
        }
        if (empty != 0) return label + " · " + empty + (es ? empty == 1 ? " libre" : " libres" : " free");
        return label + (es ? " · Orden e iconos" : " · Order and icons");
    }
}
