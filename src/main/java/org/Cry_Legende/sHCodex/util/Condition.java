package org.Cry_Legende.sHCodex.util;

import java.util.Locale;

/**
 * Condition d'un lieu (regions.yml), lue après remplacement des placeholders : « valeur == attendu » (sans les
 * majuscules), ou une valeur seule, vraie si c'est oui, true, yes ou un nombre au-dessus de 0.
 */
public final class Condition {

    private Condition() {
    }

    public static boolean met(String resolved) {
        if (resolved == null) {
            return false;
        }
        int equals = resolved.indexOf("==");
        if (equals >= 0) {
            return resolved.substring(0, equals).trim().equalsIgnoreCase(resolved.substring(equals + 2).trim());
        }
        String value = resolved.trim().toLowerCase(Locale.ROOT);
        if (value.equals("oui") || value.equals("true") || value.equals("yes")) {
            return true;
        }
        try {
            return Double.parseDouble(value) > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
