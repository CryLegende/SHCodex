package org.Cry_Legende.sHCodex.playerdata;

import org.Cry_Legende.sHCodex.SHCodex;
import org.Cry_Legende.sHCodex.network.NetworkCodex;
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
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public class PlayerDataManager implements Listener {

    private final SHCodex plugin;
    // Concurrente : chargée/sauvegardée en asynchrone (join/quit), lue sur le thread principal et par PlaceholderAPI
    private final Map<UUID, PlayerData> playerDataMap = new ConcurrentHashMap<>();
    private final File playerDataFolder;
    // Non nul seulement avec SHNetwork : les régions découvertes sont dans la base partagée, pas dans playerdata/
    private final NetworkCodex network;

    public PlayerDataManager(SHCodex plugin, NetworkCodex network) {
        this.plugin = plugin;
        this.network = network;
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
        if (network != null) {
            beginNetworkJoin(uuid); // lecture en base, hors du fil principal
            return;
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
        if (network != null) return; // mode réseau : chaque changement est écrit en base tout de suite
        PlayerData data = playerDataMap.get(uuid);
        if (data == null) return;
        writePlayerData(uuid, data);
    }

    /**
     * Sauvegarde asynchrone des données d'un joueur chargé (après une découverte), pour qu'un arrêt brutal
     * ne fasse pas perdre une découverte déjà récompensée (elle serait récompensée une seconde fois).
     */
    public void savePlayerDataAsync(UUID uuid) {
        if (network != null) return; // mode réseau : chaque changement est écrit en base tout de suite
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
        if (network != null) return; // mode réseau : rien dans playerdata/, les écritures en base se terminent à l'arrêt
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
        if (network != null) {
            beginNetworkJoin(player.getUniqueId());
            return;
        }
        // Charger les données de manière asynchrone pour éviter de lagger le thread principal
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            loadPlayerData(player.getUniqueId());
        });
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (network != null) return; // mode réseau : la tâche de sauvegarde de SHNetwork s'en charge (flushPlayer)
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

    // ------------------------------------------------------------------ mode réseau

    /**
     * Mode réseau : charge les régions du joueur qui arrive. Elles sont lues en base une fois que l'autre serveur a fini
     * de le sauvegarder (lecture lancée à la pré-connexion) ; jusqu'à la fin de la lecture, le joueur n'a pas de données
     * ici (rien ne se découvre, le menu s'excuse). Les données remplacent toujours celles d'une session précédente.
     */
    private void beginNetworkJoin(UUID uuid) {
        Optional<Map<String, Long>> loaded = network.takePreloaded(uuid);
        if (loaded.isPresent()) {
            playerDataMap.put(uuid, new PlayerData(loaded.get()));
            return;
        }
        network.loadLater(uuid, regions -> {
            if (Bukkit.getPlayer(uuid) != null) { // parti entre-temps : ses données ne reviennent pas
                playerDataMap.put(uuid, new PlayerData(regions));
            }
        });
    }

    /**
     * Mode réseau, au départ du joueur (fil principal) : oublie ses données ; le futur se termine quand les écritures
     * déjà demandées pour lui sont faites, avant que l'autre serveur ne les lise.
     */
    public CompletableFuture<Void> flushPlayer(Player player) {
        playerDataMap.remove(player.getUniqueId());
        return network.flush();
    }

    /** Une région vient d'être découverte en jeu : écrite en base (mode réseau) ou dans le fichier du joueur. */
    public void regionDiscovered(UUID uuid, String regionId) {
        if (network == null) {
            savePlayerDataAsync(uuid);
            return;
        }
        PlayerData data = playerDataMap.get(uuid);
        Long at = data == null ? null : data.getDiscoveryTimestamp(regionId);
        network.recordDiscovery(uuid, regionId, at != null ? at : System.currentTimeMillis());
    }

    /** Une région vient d'être débloquée par un administrateur (joueur de ce serveur). */
    public void regionUnlocked(UUID uuid, String regionId) {
        if (network == null) {
            savePlayerData(uuid);
            return;
        }
        regionDiscovered(uuid, regionId);
    }

    /** Une région vient d'être reverrouillée par un administrateur (joueur de ce serveur). */
    public void regionLocked(UUID uuid, String regionId) {
        if (network == null) {
            savePlayerData(uuid);
            return;
        }
        network.recordLock(uuid, regionId);
    }
}
