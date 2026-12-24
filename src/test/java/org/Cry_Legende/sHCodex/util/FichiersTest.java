package org.Cry_Legende.sHCodex.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FichiersTest {

    @Test
    void ecritEtRemplaceSansRienLaisser(@TempDir Path dossier) throws Exception {
        Path fichier = dossier.resolve("joueur.yml");
        Fichiers.ecrireAtomique(fichier, "discovered-regions:\n  henri: 1\n");
        Fichiers.ecrireAtomique(fichier, "discovered-regions:\n  henri: 1\n  nether: 2\n");
        assertEquals("discovered-regions:\n  henri: 1\n  nether: 2\n", Files.readString(fichier));
        assertFalse(Files.exists(dossier.resolve("joueur.yml.tmp")));
        try (var liste = Files.list(dossier)) {
            assertEquals(1, liste.count());
        }
    }

    /** Une faute faite à la main dans le fichier d'un joueur ne lui coûte pas ses découvertes. */
    @Test
    void unFichierIllisibleEstGardeDeCote(@TempDir Path dossier) throws Exception {
        Logger muet = Logger.getAnonymousLogger();
        muet.setUseParentHandlers(false);
        Path fichier = dossier.resolve("joueur.yml");
        String casse = "discovered-regions:\n  henri: '1\n";
        Files.writeString(fichier, casse);
        assertTrue(Fichiers.lire(fichier.toFile(), muet).getKeys(false).isEmpty());
        Fichiers.ecrireAtomique(fichier, "{}\n");
        assertEquals(casse, Files.readString(dossier.resolve("joueur.yml.illisible")));
    }
}
