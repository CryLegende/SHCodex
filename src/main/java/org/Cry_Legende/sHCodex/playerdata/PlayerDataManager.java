package org.Cry_Legende.sHCodex.playerdata;

import org.Cry_Legende.sHCodex.SHCodex;
import org.Cry_Legende.sHCodex.util.Fichiers;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public class PlayerDataManager implements Listener {

    private final SHCodex plugin;
    // Concurrente : chargée/sauvegardée en asynchrone (join/quit), lue sur le thread principal et par PlaceholderAPI
    private final Map<UUID, PlayerData> playerDataMap = new ConcurrentHashMap<>();
    private final File playerDataFolder;

    public PlayerDataManager(SHCodex plugin) {
        this.plugin = plugin;
        this.playerDataFolder = new File(plugin.getDataFolder(), "playerdata");
        if (!playerDataFolder.exists()) {
            playerDataFolder.mkdirs();
        }
    }

    /**
     * Récupère les données d'un joueur actuellement chargé en mémoire.
     *
     * @param uuid L'UUID du joueur.
     * @return Les données du joueur, ou null s'il n'est pas chargé.
     */
    public PlayerData getPlayerData(UUID uuid) {
        return playerDataMap.get(uuid);
    }

    /**
     * Charge les données d'un joueur depuis son fichier .yml.
     * Si le joueur est déjà chargé, ne fait rien.
     *
     * @param uuid L'UUID du joueur à charger.
     */
    public void loadPlayerData(UUID uuid) {
        if (playerDataMap.containsKey(uuid)) {
            return; // Déjà chargé
        }

        File playerFile = new File(playerDataFolder, uuid.toString() + ".yml");
        if (!playerFile.exists()) {
            playerDataMap.putIfAbsent(uuid, new PlayerData()); // Nouveau joueur, données vides
            return;
        }

        YamlConfiguration playerConfig = new YamlConfiguration();
        try {
            playerConfig.load(playerFile);
        } catch (IOException | InvalidConfigurationException e) {
            // Fichier illisible : le joueur repart sans région ; il faut le signaler, ses récompenses seraient redonnées
            plugin.getLogger().log(Level.SEVERE, "Fichier du joueur illisible, lu vide : " + playerFile.getName() + " (" + e.getMessage() + ")");
        }
        Map<String, Long> discoveredRegions = new HashMap<>();
        ConfigurationSection discoveredSection = playerConfig.getConfigurationSection("discovered-regions");
        if (discoveredSection != null) {
            for (String regionId : discoveredSection.getKeys(false)) {
                discoveredRegions.put(regionId, discoveredSection.getLong(regionId));
            }
        }
        // putIfAbsent : ne remplace pas des données chargées entre-temps sur un autre thread
        playerDataMap.putIfAbsent(uuid, new PlayerData(discoveredRegions));
        plugin.getLogger().fine("Loaded player data for " + uuid.toString());
    }

    /**
     * Sauvegarde les données d'un joueur chargé en mémoire dans son fichier .yml.
     *
     * @param uuid L'UUID du joueur à sauvegarder.
     */
    public void savePlayerData(UUID uuid) {
        PlayerData data = playerDataMap.get(uuid);
        if (data == null) return;
        writePlayerData(uuid, data);
    }

    /**
     * Sauvegarde asynchrone des données d'un joueur chargé (après une découverte), pour qu'un arrêt brutal
     * ne fasse pas perdre une découverte déjà récompensée (elle serait récompensée une seconde fois).
     */
    public void savePlayerDataAsync(UUID uuid) {
        PlayerData data = playerDataMap.get(uuid);
        if (data == null || !plugin.isEnabled()) return;
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> writePlayerData(uuid, data));
    }

    /**
     * Écrit l'état courant de ces données. synchronized : deux sauvegardes (quit, découverte, arrêt) n'écrivent
     * jamais le même fichier en même temps, et chacune copie l'état au moment où elle écrit (la dernière est la plus récente).
     */
    private synchronized void writePlayerData(UUID uuid, PlayerData data) {
        File playerFile = new File(playerDataFolder, uuid.toString() + ".yml");
        FileConfiguration playerConfig = new YamlConfiguration();

        // Sauvegarder les régions découvertes avec leur timestamp
        for (Map.Entry<String, Long> entry : data.getDiscoveredRegionsWithTimestamps().entrySet()) {
            playerConfig.set("discovered-regions." + entry.getKey(), entry.getValue());
        }

        try {
            // remplacement atomique : un arrêt brutal pendant l'écriture ne laisse pas un fichier tronqué, dont le
            // joueur repartirait sans région (et serait récompensé une seconde fois)
            Fichiers.ecrireAtomique(playerFile.toPath(), playerConfig.saveToString());
            plugin.getLogger().fine("Saved player data for " + uuid.toString());
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not save player data for " + uuid, e);
        }
    }

    /**
     * Sauvegarde les données de tous les joueurs actuellement chargés.
     */
    public void saveAllPlayerData() {
        for (Map.Entry<UUID, PlayerData> entry : playerDataMap.entrySet()) {
            writePlayerData(entry.getKey(), entry.getValue());
        }
    }

    /**
     * Décharge les données d'un joueur de la mémoire.
     * Utile pour les joueurs hors ligne après une commande admin.
     *
     * @param uuid L'UUID du joueur à décharger.
     */
    public void unloadPlayerData(UUID uuid) {
        playerDataMap.remove(uuid);
        plugin.getLogger().fine("Unloaded player data for " + uuid.toString());
    }


    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        // Charger les données de manière asynchrone pour éviter de lagger le thread principal
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            loadPlayerData(player.getUniqueId());
        });
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        PlayerData data = playerDataMap.get(uuid);
        if (data == null) return;
        // Sauvegarder de manière asynchrone, puis décharger sur le thread principal seulement si le joueur ne
        // s'est pas reconnecté entre-temps (sinon son chargement aurait relu un fichier pas encore écrit,
        // ou ses données auraient été déchargées alors qu'il est en ligne)
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            writePlayerData(uuid, data);
            if (!plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (Bukkit.getPlayer(uuid) == null) {
                    playerDataMap.remove(uuid, data);
                }
            });
        });
    }

    /** Une région vient d'être découverte en jeu : écrite dans le fichier du joueur. */
    public void regionDiscovered(UUID uuid, String regionId) {
        savePlayerDataAsync(uuid);
    }

    /** Une région vient d'être débloquée par un administrateur. */
    public void regionUnlocked(UUID uuid, String regionId) {
        savePlayerData(uuid);
    }

    /** Une région vient d'être reverrouillée par un administrateur. */
    public void regionLocked(UUID uuid, String regionId) {
        savePlayerData(uuid);
    }
}
