package org.Cry_Legende.sHCodex.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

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
}
