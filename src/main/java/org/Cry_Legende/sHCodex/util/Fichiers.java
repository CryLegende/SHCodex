package org.Cry_Legende.sHCodex.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Écriture de fichiers de données. */
public final class Fichiers {

    private Fichiers() {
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
