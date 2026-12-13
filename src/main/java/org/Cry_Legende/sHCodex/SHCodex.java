package org.Cry_Legende.sHCodex;

import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.flags.registry.FlagConflictException;
import com.sk89q.worldguard.protection.flags.registry.FlagRegistry;
import org.Cry_Legende.sHCodex.command.CodexCommand;
import org.Cry_Legende.sHCodex.config.ConfigManager;
import org.Cry_Legende.sHCodex.listener.MenuListener;
import org.Cry_Legende.sHCodex.listener.PlayerRegionListener;
import org.Cry_Legende.sHCodex.menu.MenuManager;
import org.Cry_Legende.sHCodex.placeholder.SHCodexExpansion;
import org.Cry_Legende.sHCodex.playerdata.PlayerDataManager;
import org.Cry_Legende.sHCodex.stats.StatsManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permission;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Level;

public class SHCodex extends JavaPlugin {

    private static SHCodex instance;
    private ConfigManager configManager;
    private MenuManager menuManager;
    private PlayerDataManager playerDataManager;
    private StatsManager statsManager;
    private WorldGuard worldGuard;
    private SHCodexExpansion expansion;
    /**
     * Fil principal du serveur, relevé à l'activation. Avec les ticks de mondes en parallèle (DivineMC), les fils des
     * mondes sont aussi des fils de tick : Bukkit.isPrimaryThread() y répond vrai, il ne sert donc pas à les distinguer.
     */
    private volatile Thread serverThread;

    public static StateFlag CODEX_REGION_FLAG;

    @Override
    public void onLoad() {
        FlagRegistry registry = WorldGuard.getInstance().getFlagRegistry();
        String flagName = "shcodex-discoverable";
        com.sk89q.worldguard.protection.flags.Flag<?> existingFlag = registry.get(flagName);

        if (existingFlag == null) {
            try {
                StateFlag flag = new StateFlag(flagName, true);
                registry.register(flag);
                CODEX_REGION_FLAG = flag;
            } catch (FlagConflictException e) {
                getLogger().log(Level.SEVERE, "A flag conflict occurred while trying to register '" + flagName + "'. This is unexpected.", e);
            }
        } else {
            if (existingFlag instanceof StateFlag) {
                CODEX_REGION_FLAG = (StateFlag) existingFlag;
            } else {
                getLogger().severe("A flag named '" + flagName + "' exists but is not of the correct type (StateFlag)! SHCodex may not function correctly.");
            }
        }
    }

    @Override
    public void onEnable() {
        instance = this;
        serverThread = Thread.currentThread();
        declarePermissions();

        if (getServer().getPluginManager().getPlugin("WorldGuard") == null) {
            getLogger().severe("WorldGuard not found! SHCodex will not work.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        worldGuard = WorldGuard.getInstance();

        // Initialisation des managers
        configManager = new ConfigManager(this);
        playerDataManager = new PlayerDataManager(this);
        menuManager = new MenuManager(this);
        statsManager = new StatsManager(this);

        // Lancement du calcul initial des stats si ce n'est pas déjà fait
        if (!statsManager.hasInitialCalculationBeenDone()) {
            statsManager.performInitialCalculation();
        }

        registerCommands();
        registerListeners();

        // Intégration avec PlaceholderAPI
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            expansion = new SHCodexExpansion(this);
            expansion.register();
        } else {
            getLogger().warning("PlaceholderAPI not found. Some features might be limited.");
        }

        // Gestion du rechargement à chaud (PlugMan)
        for (Player player : Bukkit.getOnlinePlayers()) {
            playerDataManager.loadPlayerData(player.getUniqueId());
        }
    }

    @Override
    public void onDisable() {
        if (playerDataManager != null) {
            playerDataManager.saveAllPlayerData();
        }
        if (statsManager != null) {
            statsManager.saveStatsNow();
        }
        // « persist » garde l'extension dans PlaceholderAPI : sans ce retrait, un rechargement à chaud laisserait
        // l'ancienne extension répondre avec les données de l'ancienne instance
        if (expansion != null && expansion.isRegistered()) {
            expansion.unregister();
        }
    }

    /** Vrai uniquement sur le fil principal du serveur (jamais sur le fil d'un monde ou d'une région). */
    public boolean onServerThread() {
        return Thread.currentThread() == serverThread;
    }

    /** Déclare les permissions de plugin.yml si le serveur ne l'a pas fait (chargement à chaud). */
    private void declarePermissions() {
        PluginManager pm = getServer().getPluginManager();
        for (Permission permission : getPluginMeta().getPermissions()) {
            if (pm.getPermission(permission.getName()) == null) {
                pm.addPermission(permission);
            }
        }
    }

    private void registerCommands() {
        CodexCommand codexCommand = new CodexCommand(this);
        getCommand("codex").setExecutor(codexCommand);
        getCommand("codex").setTabCompleter(codexCommand);
    }

    private void registerListeners() {
        PluginManager pm = Bukkit.getPluginManager();
        pm.registerEvents(new PlayerRegionListener(this), this);
        pm.registerEvents(new MenuListener(this), this);
        pm.registerEvents(playerDataManager, this);
    }

    // Getters
    public static SHCodex getInstance() {
        return instance;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    /** Joue au joueur un son de la section « sons » de config.yml. */
    public void son(Player joueur, String cle) {
        if (configManager != null) {
            Sons.joue(joueur, configManager.getRawConfig(), cle);
        }
    }

    public MenuManager getMenuManager() {
        return menuManager;
    }

    public PlayerDataManager getPlayerDataManager() {
        return playerDataManager;
    }

    public StatsManager getStatsManager() {
        return statsManager;
    }

    public WorldGuard getWorldGuard() {
        return worldGuard;
    }
}
