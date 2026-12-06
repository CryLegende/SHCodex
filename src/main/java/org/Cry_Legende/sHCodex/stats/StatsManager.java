package org.Cry_Legende.sHCodex.stats;

import org.Cry_Legende.sHCodex.SHCodex;
import org.Cry_Legende.sHCodex.network.NetworkCodex;
import org.Cry_Legende.sHCodex.util.Fichiers;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

public class StatsManager {

    private final SHCodex plugin;
    private final File statsFile;
    private final Map<String, Integer> discoveryCounts = new ConcurrentHashMap<>();
    // « stats-recalculated » de stats.yml : le comptage initial à partir des fichiers des joueurs a eu lieu
    private volatile boolean recalculated;
    // Une écriture de stats.yml est déjà demandée (voir saveStats)
    private final AtomicBoolean saveQueued = new AtomicBoolean();
    // Non nul seulement avec SHNetwork : les stats se comptent dans la base partagée, stats.yml n'est pas utilisé
    private final NetworkCodex network;

    public StatsManager(SHCodex plugin, NetworkCodex network) {
        this.plugin = plugin;
        this.network = network;
        this.statsFile = new File(plugin.getDataFolder(), "stats.yml");
        loadStats();
    }

    /**
     * Charge les statistiques depuis le fichier stats.yml.
     */
    public void loadStats() {
        if (network != null) {
            network.refreshStats(); // mode réseau : relues en base, appliquées par applyCounts
            return;
        }
        if (!statsFile.exists()) {
            try {
                statsFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().log(Level.SEVERE, "Could not create stats.yml", e);
            }
        }
        FileConfiguration statsConfig = YamlConfiguration.loadConfiguration(statsFile);
        recalculated = statsConfig.getBoolean("stats-recalculated", false);
        Map<String, Integer> loaded = new ConcurrentHashMap<>();
        if (statsConfig.isConfigurationSection("discovery-counts")) {
            for (String regionId : statsConfig.getConfigurationSection("discovery-counts").getKeys(false)) {
                loaded.put(regionId, statsConfig.getInt("discovery-counts." + regionId));
            }
        }
        // jamais de carte vide en cours de remplacement : les menus et les placeholders la lisent en même temps
        discoveryCounts.putAll(loaded);
        discoveryCounts.keySet().retainAll(loaded.keySet());
    }

    /**
     * Demande l'écriture de stats.yml : faite quelques secondes plus tard hors du fil de jeu, une seule écriture pour
     * toutes les découvertes d'intervalle (une découverte se produit sur un fil de monde, jamais d'écriture de
     * fichier à cet endroit).
     */
    public void saveStats() {
        if (network != null) return; // mode réseau : les stats se comptent en base
        if (!plugin.isEnabled()) {
            saveStatsNow();
            return;
        }
        if (saveQueued.compareAndSet(false, true)) {
            Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, () -> {
                saveQueued.set(false);
                saveStatsNow();
            }, 100L);
        }
    }

    /** Une écriture est demandée mais pas encore faite. */
    public boolean isSavePending() {
        return saveQueued.get();
    }

    /**
     * Écrit stats.yml tout de suite (arrêt du plugin, avant une relecture). Le fichier est remplacé d'un coup.
     */
    public synchronized void saveStatsNow() {
        if (network != null) return; // mode réseau : les stats se comptent en base
        saveQueued.set(false);
        FileConfiguration out = new YamlConfiguration();
        if (recalculated) {
            out.set("stats-recalculated", true);
        }
        for (Map.Entry<String, Integer> entry : discoveryCounts.entrySet()) {
            out.set("discovery-counts." + entry.getKey(), entry.getValue());
        }
        try {
            Fichiers.ecrireAtomique(statsFile.toPath(), out.saveToString());
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not save stats.yml", e);
        }
    }

    /**
     * Vérifie si le calcul initial des stats a déjà été effectué en regardant une clé dans stats.yml.
     *
     * @return true si le calcul a déjà été fait, false sinon.
     */
    public boolean hasInitialCalculationBeenDone() {
        if (network != null) return true; // mode réseau : pas de recalcul, la base compte les joueurs de chaque région
        return recalculated;
    }

    /**
     * Lance le recalcul complet des statistiques en parcourant tous les fichiers de données des joueurs.
     * Cette opération est lourde et doit être lancée de manière asynchrone pour ne pas lagger le serveur.
     */
    public void performInitialCalculation() {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            plugin.getLogger().info("Starting a full scan of player data to build initial stats. This may take a moment...");

            File playerDataFolder = new File(plugin.getDataFolder(), "playerdata");
            if (!playerDataFolder.exists() || !playerDataFolder.isDirectory()) {
                plugin.getLogger().warning("PlayerData folder not found. Cannot calculate initial stats.");
                return;
            }

            File[] playerFiles = playerDataFolder.listFiles((dir, name) -> name.endsWith(".yml"));
            if (playerFiles == null || playerFiles.length == 0) {
                plugin.getLogger().info("No player data files found. Initial stats calculation skipped.");
                markCalculationAsDone(); // On le marque comme fait même s'il n'y a personne pour ne pas réessayer.
                return;
            }

            Map<String, Integer> newCounts = new ConcurrentHashMap<>();

            for (File playerFile : playerFiles) {
                FileConfiguration pConfig = YamlConfiguration.loadConfiguration(playerFile);
                ConfigurationSection discoveredSection = pConfig.getConfigurationSection("discovered-regions");
                if (discoveredSection != null) {
                    for (String regionId : discoveredSection.getKeys(false)) {
                        newCounts.put(regionId, newCounts.getOrDefault(regionId, 0) + 1);
                    }
                }
            }

            // On retourne sur le thread principal pour mettre à jour la map en mémoire et sauvegarder
            Bukkit.getScheduler().runTask(plugin, () -> {
                discoveryCounts.clear();
                discoveryCounts.putAll(newCounts);
                markCalculationAsDone();
                saveStatsNow();
                plugin.getLogger().info("Successfully calculated and saved initial stats for " + discoveryCounts.size() + " regions from " + playerFiles.length + " player files.");
            });
        });
    }

    /**
     * Ajoute la clé 'stats-recalculated: true' au fichier de config.
     */
    private void markCalculationAsDone() {
        recalculated = true;
    }

    /**
     * Mode réseau : remplace les compteurs par ceux de la base (appelé hors du fil principal, sans jamais laisser la map
     * vide pendant le remplacement).
     */
    public void applyCounts(Map<String, Integer> counts) {
        discoveryCounts.putAll(counts);
        discoveryCounts.keySet().retainAll(counts.keySet());
    }

    public int getDiscoveryCount(String regionId) {
        return discoveryCounts.getOrDefault(regionId, 0);
    }

    /** Atomique : deux joueurs qui découvrent la même région sur deux fils de monde sont comptés tous les deux. */
    public void incrementDiscoveryCount(String regionId) {
        discoveryCounts.merge(regionId, 1, Integer::sum);
    }

    public void decrementDiscoveryCount(String regionId) {
        discoveryCounts.computeIfPresent(regionId, (id, count) -> count > 0 ? count - 1 : count);
    }
}
