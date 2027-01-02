package app.lawnchair.personal;

import java.util.HashSet;
import java.util.Set;

/** One action target per distinct phone number, scoped to a single read of the provider. */
final class FavoriteContact {
    final String name, number, international;

    FavoriteContact(String name, String number, String international) {
        this.number = number;
        this.name = name == null || name.trim().isEmpty() ? number : name.trim();
        this.international = international;
    }

    static String international(String normalized, String number) {
        if (normalized != null && normalized.matches("\\+[1-9][0-9]{6,14}")) return normalized;
        return number != null && number.matches("\\+[1-9][0-9]{6,14}") ? number : null;
    }

    static boolean ordinary(String digits) {
        return digits != null && digits.matches("\\+?[0-9]{3,15}");
    }

    static final class Unique {
        private final Set<String> seen = new HashSet<>();
        boolean add(long contact, String digits, String international) {
            return ordinary(digits) && seen.add(contact + ":" + (international == null ? digits : international));
        }
    }
}
