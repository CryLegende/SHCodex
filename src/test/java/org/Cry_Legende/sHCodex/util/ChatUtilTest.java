package org.Cry_Legende.sHCodex.util;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.ChatColor;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SuppressWarnings("deprecation")
class ChatUtilTest {

    @Test
    void colorizeFaitComme_ChatColor() {
        String alphabet = "&&&§abcdefklmnorxzABCDEFKLMNORXZ0123456789 -é#";
        Random hasard = new Random(7);
        for (int i = 0; i < 20_000; i++) {
            StringBuilder b = new StringBuilder();
            for (int j = hasard.nextInt(14); j > 0; j--) b.append(alphabet.charAt(hasard.nextInt(alphabet.length())));
            String texte = b.toString();
            assertEquals(ChatColor.translateAlternateColorCodes('&', texte), ChatUtil.colorize(texte), texte);
            assertEquals(ChatColor.stripColor(ChatUtil.colorize(texte)), ChatUtil.stripColors(ChatUtil.colorize(texte)), texte);
        }
    }

    @Test
    void casLimites() {
        assertEquals("", ChatUtil.colorize(null));
        assertEquals("A & B", ChatUtil.colorize("A & B"));
        assertEquals("§aVert §lgras", ChatUtil.colorize("&aVert &Lgras"));
        assertEquals("fin &", ChatUtil.colorize("fin &"));
    }

    @Test
    void composantGardeLeTexteEtLesCouleurs() {
        var composant = ChatUtil.component("&7&l« &c&lSH &8&l» &7Bonjour &6Cry");
        assertEquals("« SH » Bonjour Cry", PlainTextComponentSerializer.plainText().serialize(composant));
        assertEquals("A & B", PlainTextComponentSerializer.plainText().serialize(ChatUtil.component("A & B")));
    }
}
