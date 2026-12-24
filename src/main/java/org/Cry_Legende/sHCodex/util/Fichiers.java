package org.Cry_Legende.sHCodex.util;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.logging.Logger;

/** Lecture et écriture des fichiers de données (découvertes d'un joueur, compteurs). */
public final class Fichiers {

    private Fichiers() {
    }

    /**
     * Le contenu du fichier, vide s'il n'existe pas. Illisible (une faute en le modifiant à la main), il est gardé sous le nom
     * {@code <fichier>.illisible} : l'écriture suivante l'aurait remplacé par un fichier vide.
     */
    public static YamlConfiguration lire(File fichier, Logger journal) {
        YamlConfiguration yaml = new YamlConfiguration();
        if (!fichier.isFile()) {
            return yaml;
        }
        try {
            yaml.load(fichier);
        } catch (IOException | InvalidConfigurationException e) {
            Path garde = fichier.toPath().resolveSibling(fichier.getName() + ".illisible");
            try {
                Files.move(fichier.toPath(), garde, StandardCopyOption.REPLACE_EXISTING);
                journal.severe(fichier.getName() + " est illisible : il est gardé sous le nom " + garde.getFileName() + " et un fichier neuf commence."
                    + " Pour le reprendre, serveur éteint : corriger la faute, puis lui rendre son nom.");
            } catch (IOException deplacement) {
                journal.severe(fichier.getName() + " est illisible et n'a pas pu être mis de côté (" + deplacement.getMessage() + ") : il sera remplacé.");
            }
        }
        return yaml;
    }

    /**
     * Écrit le texte à côté (« .tmp ») puis remplace le fichier d'un coup : un arrêt brutal pendant l'écriture laisse
     * l'ancien fichier intact au lieu d'un fichier tronqué.
     */
    public static void ecrireAtomique(Path cible, String texte) throws IOException {
        Path temporaire = cible.resolveSibling(cible.getFileName() + ".tmp");
        Files.writeString(temporaire, texte, StandardCharsets.UTF_8);
        try {
            Files.move(temporaire, cible, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporaire, cible, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
