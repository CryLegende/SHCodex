package org.Cry_Legende.sHCodex.config;

import org.Cry_Legende.sHCodex.FichierConfig;
import org.Cry_Legende.sHCodex.NomsJeu;
import org.Cry_Legende.sHCodex.SHCodex;
import org.Cry_Legende.sHCodex.util.ChatUtil;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.stream.Collectors;

public class ConfigManager {

    private final SHCodex plugin;
    private FileConfiguration config;
    private FileConfiguration regionsConfig;
    private FileConfiguration menuConfig;

    private File configFile;
    private File regionsFile;
    private File menuFile;

    // Cached values
    private List<String> blacklistedWorlds;
    // Remplacées en bloc au rechargement (volatile) : PlaceholderAPI peut les lire hors du thread principal
    private volatile Map<String, RegionConfig> regionConfigs = new HashMap<>();
    // Index pour PlayerMoveEvent : id de région WorldGuard en minuscules -> régions du Codex
    private volatile Map<String, List<RegionConfig>> regionsByWorldGuardId = new HashMap<>();
    private String menuTitle;
    private int menuSize;
    private Map<Integer, MenuItemConfig> menuStaticItems = new HashMap<>();
    private MenuItemConfig menuFillerItem;
    private List<String> extraUndiscoveredLore = new ArrayList<>();
    private List<String> extraDiscoveredLore = new ArrayList<>();
    private List<Integer> regionItemSlots = new ArrayList<>();

    // Cached messages
    private String noPermissionMessage;
    private String reloadMessage;
    private String playerOnlyMessage;
    private String worldBlacklistedMessage;

    // Cached admin messages
    private String adminUsageMessage, adminPlayerNotFoundMessage, adminRegionNotFoundMessage;
    private String adminAlreadyUnlockedMessage, adminUnlockSuccessMessage;
    private String adminNotYetUnlockedMessage, adminLockSuccessMessage;
    private String adminListHeader, adminListFormatDiscovered, adminListFormatUndiscovered;

    public ConfigManager(SHCodex plugin) {
        this.plugin = plugin;
        configFile = new File(plugin.getDataFolder(), "config.yml");
        regionsFile = new File(plugin.getDataFolder(), "regions.yml");
        menuFile = new File(plugin.getDataFolder(), "menu.yml");
        // au démarrage, un fichier illisible est lu vide (erreur dans la console) : le plugin démarre quand même
        appliquer(lireOuVide("config.yml", configFile), lireOuVide("regions.yml", regionsFile), lireOuVide("menu.yml", menuFile));
    }

    /**
     * Relit config.yml, regions.yml et menu.yml. Si l'un des trois n'est pas du YAML valide, rien ne change et
     * l'exception nomme le fichier.
     */
    public void loadConfigs() throws InvalidConfigurationException {
        YamlConfiguration c = lire("config.yml", configFile);
        YamlConfiguration r = lire("regions.yml", regionsFile);
        YamlConfiguration m = lire("menu.yml", menuFile);
        appliquer(c, r, m);
    }

    /**
     * config.yml est complété des options nouvelles du jar (la liste des mondes du serveur reste la sienne) ;
     * regions.yml et menu.yml sont du contenu, lus tels quels.
     */
    private YamlConfiguration lire(String nom, File fichier) throws InvalidConfigurationException {
        if (!fichier.exists()) {
            plugin.saveResource(nom, false);
        }
        try {
            if (fichier == configFile) {
                return FichierConfig.charger(plugin, nom, "blacklist-worlds");
            }
            YamlConfiguration y = new YamlConfiguration();
            y.load(fichier);
            return y;
        } catch (IOException e) {
            throw new InvalidConfigurationException(nom + " : " + e.getMessage(), e);
        } catch (InvalidConfigurationException e) {
            throw fichier == configFile ? e : new InvalidConfigurationException(nom + " : " + e.getMessage(), e);
        }
    }

    private YamlConfiguration lireOuVide(String nom, File fichier) {
        try {
            return lire(nom, fichier);
        } catch (InvalidConfigurationException e) {
            plugin.getLogger().severe("Fichier illisible, lu vide : " + e.getMessage());
            return new YamlConfiguration();
        }
    }

    private void appliquer(YamlConfiguration c, YamlConfiguration r, YamlConfiguration m) {
        config = c;
        regionsConfig = r;
        menuConfig = m;

        // Charger les valeurs de config.yml
        String prefix = ChatUtil.colorize(config.getString("messages.prefix", ""));
        blacklistedWorlds = config.getStringList("blacklist-worlds");
        noPermissionMessage = prefix + ChatUtil.colorize(texte("messages.no-permission", "&cYou don't have permission."));
        reloadMessage = prefix + ChatUtil.colorize(texte("messages.reload", "&aSHCodex reloaded successfully!"));
        playerOnlyMessage = prefix + ChatUtil.colorize(texte("messages.player-only", "&cThis command can only be run by a player."));
        worldBlacklistedMessage = prefix + ChatUtil.colorize(texte("messages.world-blacklisted", "&cYou cannot open the Codex in this world."));

        // Charger les messages admin
        adminUsageMessage = prefix + ChatUtil.colorize(texte("messages.admin.usage", "&cUsage: /codex admin <player> <list|unlock|lock> [region_id]"));
        adminPlayerNotFoundMessage = prefix + ChatUtil.colorize(texte("messages.admin.player-not-found", "&cPlayer '{player}' not found."));
        adminRegionNotFoundMessage = prefix + ChatUtil.colorize(texte("messages.admin.region-not-found", "&cRegion '{region_id}' not found."));
        adminAlreadyUnlockedMessage = prefix + ChatUtil.colorize(texte("messages.admin.already-unlocked", "&e{player} has already unlocked {region_name}."));
        adminUnlockSuccessMessage = prefix + ChatUtil.colorize(texte("messages.admin.unlock-success", "&aUnlocked {region_name} for {player}."));
        adminNotYetUnlockedMessage = prefix + ChatUtil.colorize(texte("messages.admin.not-yet-unlocked", "&e{player} has not unlocked {region_name} yet."));
        adminLockSuccessMessage = prefix + ChatUtil.colorize(texte("messages.admin.lock-success", "&cLocked {region_name} for {player}."));
        adminListHeader = ChatUtil.colorize(texte("messages.admin.list-header", "&6--- {player}'s Codex ({discovered}/{total}) ---"));
        adminListFormatDiscovered = ChatUtil.colorize(texte("messages.admin.list-format-discovered", "&e✔ {region_name}"));
        adminListFormatUndiscovered = ChatUtil.colorize(texte("messages.admin.list-format-undiscovered", "&c✖ {region_name}"));

        // Charger les régions
        loadRegionConfigs();

        // Charger la configuration du menu
        loadMenuConfig();
    }

    private void loadRegionConfigs() {
        Map<String, RegionConfig> loaded = new HashMap<>();
        Map<String, List<RegionConfig>> byWorldGuardId = new HashMap<>();
        ConfigurationSection regionsSection = regionsConfig.getConfigurationSection("regions");
        if (regionsSection != null) {
            for (String key : regionsSection.getKeys(false)) {
                ConfigurationSection rSec = regionsSection.getConfigurationSection(key);
                if (rSec == null) continue;

                String wgRegionId = rSec.getString("worldguard-region-id");
                String worldName = rSec.getString("world");
                String displayName = ChatUtil.colorize(rSec.getString("display-name", "&7Unknown Region"));

                Material undiscoveredMat = Material.matchMaterial(rSec.getString("item-undiscovered.material", "BOOK"));
                String undiscoveredName = ChatUtil.colorize(rSec.getString("item-undiscovered.name", "&c???"));
                List<String> undiscoveredLore = rSec.getStringList("item-undiscovered.lore").stream().map(ChatUtil::colorize).collect(Collectors.toList());
                MenuItemConfig undiscoveredItem = new MenuItemConfig(undiscoveredMat != null ? undiscoveredMat : Material.BARRIER, undiscoveredName, undiscoveredLore, null, null);


                Material discoveredMat = Material.matchMaterial(rSec.getString("item-discovered.material", "WRITABLE_BOOK"));
                String discoveredName = ChatUtil.colorize(rSec.getString("item-discovered.name", "&a{region_name}"));
                List<String> discoveredLore = rSec.getStringList("item-discovered.lore").stream().map(ChatUtil::colorize).collect(Collectors.toList());
                String discoveredClickAction = rSec.getString("item-discovered.click-action");
                MenuItemConfig discoveredItem = new MenuItemConfig(discoveredMat != null ? discoveredMat : Material.EMERALD_BLOCK, discoveredName, discoveredLore, discoveredClickAction, null);


                List<RewardAction> rewards = new ArrayList<>();
                ConfigurationSection rewardsSec = rSec.getConfigurationSection("rewards");
                if (rewardsSec != null) {
                    for (String rewardKey : rewardsSec.getKeys(false)) {
                        ConfigurationSection rewardActionSec = rewardsSec.getConfigurationSection(rewardKey);
                        if (rewardActionSec == null) continue;
                        String typeStr = rewardActionSec.getString("type");
                        String value = rewardActionSec.getString("value");
                        // Sans type ou sans valeur : NullPointerException au chargement ou à la découverte
                        if (typeStr == null || value == null) {
                            plugin.getLogger().warning("Reward '" + rewardKey + "' of region '" + key + "' has no type or value. Skipping.");
                            continue;
                        }
                        float volume = (float) rewardActionSec.getDouble("volume", 1.0);
                        float pitch = (float) rewardActionSec.getDouble("pitch", 1.0);
                        int fadeIn = rewardActionSec.getInt("fadein", 10);
                        int stay = rewardActionSec.getInt("stay", 70);
                        int fadeOut = rewardActionSec.getInt("fadeout", 20);

                        try {
                            RewardAction.ActionType type = RewardAction.ActionType.valueOf(typeStr.toUpperCase());
                            rewards.add(new RewardAction(type, value, volume, pitch, fadeIn, stay, fadeOut));
                        } catch (IllegalArgumentException e) {
                            plugin.getLogger().warning("Invalid reward type '" + typeStr + "' for region '" + key + "'. Skipping.");
                        }
                    }
                }
                RegionConfig regionConfig = new RegionConfig(key, wgRegionId, worldName, displayName, undiscoveredItem, discoveredItem, rewards);
                loaded.put(key, regionConfig);
                if (wgRegionId == null || wgRegionId.isEmpty()) {
                    plugin.getLogger().warning("Region '" + key + "' has no worldguard-region-id: it cannot be discovered.");
                } else {
                    byWorldGuardId.computeIfAbsent(wgRegionId.toLowerCase(Locale.ROOT), k -> new ArrayList<>()).add(regionConfig);
                }
            }
        }
        regionConfigs = loaded;
        regionsByWorldGuardId = byWorldGuardId;
        plugin.getLogger().info(regionConfigs.size() + " région(s) chargée(s).");
    }

    /** Lignes ajoutées sous le lore de toutes les régions (menu.yml, region-extra-lore). */
    public List<String> getExtraUndiscoveredLore() {
        return extraUndiscoveredLore;
    }

    public List<String> getExtraDiscoveredLore() {
        return extraDiscoveredLore;
    }

    private void loadMenuConfig() {
        menuStaticItems.clear();
        menuTitle = ChatUtil.colorize(menuConfig.getString("title", "&8Codex Menu - Page {page}/{max_pages}"));
        menuSize = menuConfig.getInt("size", 54);
        if (menuSize % 9 != 0 || menuSize < 9 || menuSize > 54) {
            plugin.getLogger().warning("Invalid menu size in menu.yml. Defaulting to 54.");
            menuSize = 54;
        }

        extraUndiscoveredLore = menuConfig.getStringList("region-extra-lore.undiscovered").stream().map(ChatUtil::colorize).collect(Collectors.toList());
        extraDiscoveredLore = menuConfig.getStringList("region-extra-lore.discovered").stream().map(ChatUtil::colorize).collect(Collectors.toList());

        ConfigurationSection itemsSection = menuConfig.getConfigurationSection("static-items");
        if (itemsSection != null) {
            for (String key : itemsSection.getKeys(false)) {
                ConfigurationSection itemSec = itemsSection.getConfigurationSection(key);
                if (itemSec == null) continue;
                int slot = itemSec.getInt("slot", -1);
                if (slot < 0 || slot >= menuSize) {
                    plugin.getLogger().warning("Invalid slot for static item '" + key + "'. Skipping.");
                    continue;
                }
                Material mat = Material.matchMaterial(itemSec.getString("material", "STONE"));
                String name = ChatUtil.colorize(itemSec.getString("name", " "));
                List<String> lore = itemSec.getStringList("lore").stream().map(ChatUtil::colorize).collect(Collectors.toList());
                String action = itemSec.getString("action");
                menuStaticItems.put(slot, new MenuItemConfig(mat != null ? mat : Material.BARRIER, name, lore, action, null));
            }
        }

        ConfigurationSection fillerSec = menuConfig.getConfigurationSection("filler-item");
        if (fillerSec != null && fillerSec.getBoolean("enabled", false)) {
            Material mat = Material.matchMaterial(fillerSec.getString("material", "BLACK_STAINED_GLASS_PANE"));
            String name = ChatUtil.colorize(fillerSec.getString("name", " "));
            List<String> lore = fillerSec.getStringList("lore").stream().map(ChatUtil::colorize).collect(Collectors.toList());
            String action = fillerSec.getString("action");
            menuFillerItem = new MenuItemConfig(mat != null ? mat : Material.BLACK_STAINED_GLASS_PANE, name, lore, action, null);
        } else {
            menuFillerItem = null;
        }

        regionItemSlots = menuConfig.getIntegerList("region-item-slots");
        if (regionItemSlots.isEmpty()) {
            for (int i = 0; i < menuSize; i++) {
                if (!menuStaticItems.containsKey(i)) {
                    regionItemSlots.add(i);
                }
            }
        }
    }

    public void reloadConfigs() throws InvalidConfigurationException {
        loadConfigs();
    }

    /** Texte de config.yml, sinon celui du jar, sinon {@code defaut} (fichier lu vide). */
    private String texte(String chemin, String defaut) {
        String t = config.getString(chemin);
        return t != null ? t : defaut;
    }

    /** config.yml tel que lu au dernier chargement (section reseau du mode réseau). */
    public FileConfiguration getRawConfig() {
        return config;
    }

    /**
     * Message de la section messages.admin, avec le préfixe ; la valeur par défaut sert quand la clé manque dans le
     * config.yml du serveur (un fichier plus ancien que le plugin).
     */
    public String adminMessage(String key, String defaultValue) {
        String prefix = ChatUtil.colorize(config.getString("messages.prefix", ""));
        return prefix + ChatUtil.colorize(texte("messages.admin." + key, defaultValue));
    }

    /** Message de la section messages, avec le préfixe ; la valeur par défaut sert quand la clé manque. */
    public String message(String key, String defaultValue) {
        String prefix = ChatUtil.colorize(config.getString("messages.prefix", ""));
        return prefix + ChatUtil.colorize(texte("messages." + key, defaultValue));
    }

    /** Texte de la section messages, sans préfixe (nom d'objet, mot glissé dans un texte). */
    public String rawMessage(String key, String defaultValue) {
        return ChatUtil.colorize(texte("messages." + key, defaultValue));
    }

    // Getters
    public List<String> getBlacklistedWorlds() {
        return blacklistedWorlds;
    }

    public Map<String, RegionConfig> getRegionConfigs() {
        return regionConfigs;
    }

    public RegionConfig getRegionConfig(String id) {
        return regionConfigs.get(id);
    }

    /** Régions du Codex liées à cette région WorldGuard (insensible à la casse), liste vide sinon. */
    public List<RegionConfig> getRegionsByWorldGuardId(String worldGuardRegionId) {
        return regionsByWorldGuardId.getOrDefault(worldGuardRegionId.toLowerCase(Locale.ROOT), List.of());
    }

    /**
     * Son lu en config : ancien nom (ENTITY_PLAYER_LEVELUP) ou clé (minecraft:entity.player.levelup).
     *
     * @return le son, ou null s'il est inconnu (l'appelant écrit l'avertissement)
     */
    public static Sound sound(String raw) {
        return NomsJeu.son(raw, null, null);
    }

    public String getMenuTitle() {
        return menuTitle;
    }

    public int getMenuSize() {
        return menuSize;
    }

    public Map<Integer, MenuItemConfig> getMenuStaticItems() {
        return menuStaticItems;
    }

    public MenuItemConfig getMenuFillerItem() {
        return menuFillerItem;
    }

    public List<Integer> getRegionItemSlots() {
        return regionItemSlots;
    }

    public String getNoPermissionMessage() {
        return noPermissionMessage;
    }

    public String getReloadMessage() {
        return reloadMessage;
    }

    public String getPlayerOnlyMessage() {
        return playerOnlyMessage;
    }

    public String getWorldBlacklistedMessage() {
        return worldBlacklistedMessage;
    }

    // Getters for admin messages
    public String getAdminUsageMessage() {
        return adminUsageMessage;
    }

    public String getAdminPlayerNotFoundMessage() {
        return adminPlayerNotFoundMessage;
    }

    public String getAdminRegionNotFoundMessage() {
        return adminRegionNotFoundMessage;
    }

    public String getAdminAlreadyUnlockedMessage() {
        return adminAlreadyUnlockedMessage;
    }

    public String getAdminUnlockSuccessMessage() {
        return adminUnlockSuccessMessage;
    }

    public String getAdminNotYetUnlockedMessage() {
        return adminNotYetUnlockedMessage;
    }

    public String getAdminLockSuccessMessage() {
        return adminLockSuccessMessage;
    }

    public String getAdminListHeader() {
        return adminListHeader;
    }

    public String getAdminListFormatDiscovered() {
        return adminListFormatDiscovered;
    }

    public String getAdminListFormatUndiscovered() {
        return adminListFormatUndiscovered;
    }
}
