package org.Cry_Legende.sHCodex.playerdata;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerDataTest {

    @Test
    void uneRegionNEstDecouverteQuUneFois() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        for (int tour = 0; tour < 300; tour++) {
            PlayerData data = new PlayerData();
            CountDownLatch depart = new CountDownLatch(1);
            AtomicInteger gagnants = new AtomicInteger();
            List<Future<?>> taches = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                taches.add(pool.submit((Callable<Void>) () -> {
                    depart.await();
                    if (data.discoverRegion("henri")) gagnants.incrementAndGet();
                    return null;
                }));
            }
            depart.countDown();
            for (Future<?> f : taches) f.get();
            assertEquals(1, gagnants.get());
            assertEquals(1, data.getDiscoveredCount());
        }
        pool.shutdown();
    }

    @Test
    void reverrouillerRendLeBon() {
        PlayerData data = new PlayerData(Map.of("a", 5L));
        assertTrue(data.hasDiscovered("a"));
        assertTrue(data.undiscoverRegion("a"));
        assertFalse(data.undiscoverRegion("a"));
        assertFalse(data.hasDiscovered("a"));
        assertTrue(data.discoverRegion("a"));
        assertFalse(data.discoverRegion("a"));
    }

    @Test
    void toutDecouvert() {
        PlayerData data = new PlayerData(Map.of("a", 1L, "b", 2L));
        assertTrue(data.hasDiscoveredAll(Set.of("a", "b")));
        assertFalse(data.hasDiscoveredAll(Set.of("a", "b", "c")));
        assertTrue(data.hasDiscoveredAll(Set.of()));
    }

    /** Le codex affiche « 20/20 » : une région de fête retirée de regions.yml ne fait pas passer un joueur à « 21/20 ». */
    @Test
    void seulesLesRegionsDuFichierSontComptees() {
        PlayerData data = new PlayerData(Map.of("henri", 1L, "nether", 2L, "christmas", 3L));
        assertEquals(3, data.getDiscoveredCount());
        assertEquals(2, data.countAmong(Set.of("henri", "nether", "grotte")));
        assertEquals(0, data.countAmong(Set.of()));
    }
}
