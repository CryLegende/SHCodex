package org.Cry_Legende.sHCodex.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.regex.Pattern;

/** Textes à l'ancienne mode (codes « & » ou « § ») pour les messages, titres et noms de menu. */
public final class ChatUtil {

    private static final String CODES = "0123456789AaBbCcDdEeFfKkLlMmNnOoRrXx";
    private static final Pattern COULEURS = Pattern.compile("(?i)§[0-9A-FK-ORX]");
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder().character('§').hexColors().build();

    private ChatUtil() {
    }

    /** « &c » devient « §c » ; un « & » qui n'est pas suivi d'un code reste tel quel. */
    public static String colorize(String message) {
        if (message == null) {
            return "";
        }
        char[] texte = message.toCharArray();
        for (int i = 0; i < texte.length - 1; i++) {
            if (texte[i] == '&' && CODES.indexOf(texte[i + 1]) > -1) {
                texte[i] = '§';
                texte[i + 1] = Character.toLowerCase(texte[i + 1]);
            }
        }
        return new String(texte);
    }

    /** Le texte sans ses codes couleur. */
    public static String stripColors(String texte) {
        return texte == null ? null : COULEURS.matcher(texte).replaceAll("");
    }

    /** Texte avec codes couleur (« & » ou « § ») en composant, pour les titres et les titres d'inventaire. */
    public static Component component(String texte) {
        return LEGACY.deserialize(colorize(texte));
    }
}
