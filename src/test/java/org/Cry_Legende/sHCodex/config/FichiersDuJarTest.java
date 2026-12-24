package org.Cry_Legende.sHCodex.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Les fichiers livrés et le code disent la même chose. */
class FichiersDuJarTest {

    private static YamlConfiguration jar(String nom) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(new File("src/main/resources", nom));
        return yaml;
    }

    @Test
    void chaqueTexteExisteEtSert() throws Exception {
        ConfigurationSection messages = jar("config.yml").getConfigurationSection("messages");
        Set<String> ecrits = new TreeSet<>(messages.getKeys(true));
        ecrits.removeIf(messages::isConfigurationSection);
        Set<String> employes = new TreeSet<>();
        Pattern cle = Pattern.compile("message\\(\"([a-z.-]+)\"");
        try (Stream<Path> fichiers = Files.walk(Path.of("src/main/java"))) {
            for (Path fichier : fichiers.filter(f -> f.toString().endsWith(".java")).toList()) {
                Matcher m = cle.matcher(Files.readString(fichier, StandardCharsets.UTF_8));
                while (m.find()) {
                    employes.add(m.group(1));
                }
            }
        }
        assertEquals(employes, ecrits);
    }

    @Test
    void lesCasesDuMenuTiennentDansSaTaille() throws Exception {
        YamlConfiguration menu = jar("menu.yml");
        int taille = menu.getInt("size");
        assertEquals(15, menu.getIntegerList("region-item-slots").stream().filter(c -> c >= 0 && c < taille).count());
        ConfigurationSection fixes = menu.getConfigurationSection("static-items");
        for (String cle : fixes.getKeys(false)) {
            assertTrue(fixes.getInt(cle + ".slot", -1) >= 0 && fixes.getInt(cle + ".slot") < taille, cle);
        }
    }

    @Test
    void lesRecompensesDExempleSontLues() throws Exception {
        ConfigurationSection regions = jar("regions.yml").getConfigurationSection("regions");
        for (String region : regions.getKeys(false)) {
            ConfigurationSection recompenses = regions.getConfigurationSection(region + ".rewards");
            for (String cle : recompenses.getKeys(false)) {
                assertNotNull(RewardAction.ActionType.of(recompenses.getString(cle + ".type")), region + "." + cle);
                assertNotNull(recompenses.getString(cle + ".value"), region + "." + cle);
            }
        }
        assertEquals(RewardAction.ActionType.TITLE, RewardAction.ActionType.of(" title "));
        assertNull(RewardAction.ActionType.of("TITRE"));
        assertNull(RewardAction.ActionType.of(null));
    }
}
