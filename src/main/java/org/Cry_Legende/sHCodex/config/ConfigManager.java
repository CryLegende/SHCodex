package org.Cry_Legende.sHCodex.config;

import org.Cry_Legende.sHCodex.SHCodex;
import org.Cry_Legende.sHCodex.util.ChatUtil;
import org.Cry_Legende.socle.FichierConfig;
import org.Cry_Legende.socle.NomsJeu;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * config.yml, regions.yml et menu.yml. Tout est remplacé d'un coup (volatile) à chaque lecture : les fils de jeu et
 * PlaceholderAPI lisent pendant un rechargement, et voient l'ancien ou le nouveau, jamais un mélange.
 */
public class ConfigManager {

    private static final int DEFAULT_MENU_SIZE = 54;

    /** Réglages de « teleportation » de config.yml, relus une fois par chargement et non à chaque téléportation. */
    public record Teleportation(boolean bloquerVersJoueur, Set<String> causes, double rayon) {
    }

    private final SHCodex plugin;
    private volatile FileConfiguration config;
    private volatile List<String> blacklistedWorlds = List.of();
    private volatile Teleportation teleportation;

    private volatile Map<String, RegionConfig> regionConfigs = Map.of();
    // Index pour PlayerMoveEvent : id de région WorldGuard en minuscules -> régions du codex
    private volatile Map<String, List<RegionConfig>> regionsByWorldGuardId = Map.of();
    // Mondes (en minuscules) où au moins une zone du codex existe : ailleurs, un déplacement n'a rien à chercher
    private volatile Set<String> codexWorlds = Set.of();

    private volatile String menuTitle;
    private volatile int menuSize;
    private volatile Map<Integer, MenuItemConfig> menuStaticItems = Map.of();
    private volatile MenuItemConfig menuFillerItem;
    private volatile List<Integer> regionItemSlots = List.of();
    private volatile List<String> extraUndiscoveredLore = List.of();
    private volatile List<String> extraDiscoveredLore = List.of();
    private volatile List<String> clickHint = List.of();

    public ConfigManager(SHCodex plugin) {
        this.plugin = plugin;
        // au démarrage, un fichier illisible n'arrête pas le plugin : celui du jar sert, sauf ses régions d'exemple
        YamlConfiguration c = readOrJar("config.yml");
        YamlConfiguration m = readOrJar("menu.yml", "static-items");
        YamlConfiguration r;
        try {
            r = readRegions();
        } catch (IOException | InvalidConfigurationException e) {
            plugin.getLogger().severe(e.getMessage() + ". Aucune région n'est chargée en attendant.");
            r = new YamlConfiguration();
        }
        apply(c, r, m);
    }

    /**
     * Relit les trois fichiers. Si l'un est illisible, rien ne change et l'exception dit lequel et pourquoi.
     */
    public void reloadConfigs() throws IOException, InvalidConfigurationException {
        YamlConfiguration c = FichierConfig.charger(plugin, "config.yml");
        YamlConfiguration r = readRegions();
        YamlConfiguration m = FichierConfig.charger(plugin, "menu.yml", "static-items");
        apply(c, r, m);
    }

    private YamlConfiguration readRegions() throws IOException, InvalidConfigurationException {
        return FichierConfig.charger(plugin, "regions.yml", "regions");
    }

    private YamlConfiguration readOrJar(String name, String... contents) {
        try {
            return FichierConfig.charger(plugin, name, contents);
        } catch (IOException | InvalidConfigurationException e) {
            plugin.getLogger().severe(e.getMessage() + ". Les valeurs du jar s'appliquent en attendant.");
            return YamlConfiguration.loadConfiguration(new InputStreamReader(plugin.getResource(name), StandardCharsets.UTF_8));
        }
    }

    private void apply(YamlConfiguration c, YamlConfiguration r, YamlConfiguration m) {
        config = c;
        blacklistedWorlds = c.getStringList("blacklist-worlds");
        teleportation = new Teleportation(c.getBoolean("teleportation.bloquer-vers-joueur"),
            Set.copyOf(c.getStringList("teleportation.causes")), c.getDouble("teleportation.rayon"));
        loadRegions(r);
        loadMenu(m);
    }

    // ------------------------------------------------------------------ regions.yml

    private void loadRegions(YamlConfiguration yaml) {
        Map<String, RegionConfig> loaded = new HashMap<>();
        Map<String, List<RegionConfig>> byWorldGuardId = new HashMap<>();
        Set<String> worlds = new HashSet<>();
        ConfigurationSection regions = yaml.getConfigurationSection("regions");
        for (String id : regions == null ? Set.<String>of() : regions.getKeys(false)) {
            ConfigurationSection section = regions.getConfigurationSection(id);
            if (section == null) continue;
            String where = "regions.yml, regions." + id;

            MenuItemConfig undiscovered = new MenuItemConfig(material(section, "item-undiscovered.material", Material.BOOK, where),
                ChatUtil.colorize(section.getString("item-undiscovered.name", "&c???")), colored(section, "item-undiscovered.lore"), null);
            MenuItemConfig discovered = new MenuItemConfig(material(section, "item-discovered.material", Material.WRITABLE_BOOK, where),
                ChatUtil.colorize(section.getString("item-discovered.name", "&a{region_name}")), colored(section, "item-discovered.lore"),
                section.getString("item-discovered.click-action"));
            ConfigurationSection secret = section.getConfigurationSection("item-discovered.secret");

            String world = section.getString("world", "");
            RegionConfig region = new RegionConfig(id, world, ChatUtil.colorize(section.getString("display-name", id)), undiscovered, discovered,
                rewards(section.getConfigurationSection("rewards"), where + ".rewards."), section.getString("item-discovered.click-if", ""),
                secret == null ? null : new RegionConfig.Secret(secret.getString("done-if", ""), colored(secret, "done"), colored(secret, "otherwise")));
            loaded.put(id, region);

            String worldGuardId = section.getString("worldguard-region-id", "");
            if (worldGuardId.isBlank() || world.isBlank()) {
                plugin.getLogger().warning(where + " : il faut worldguard-region-id et world, ce lieu ne peut pas être découvert.");
            } else {
                byWorldGuardId.computeIfAbsent(worldGuardId.toLowerCase(Locale.ROOT), k -> new ArrayList<>()).add(region);
                worlds.add(world.toLowerCase(Locale.ROOT));
            }
        }
        codexWorlds = Set.copyOf(worlds);
        regionConfigs = loaded;
        regionsByWorldGuardId = byWorldGuardId;
        plugin.getLogger().info(loaded.size() + " région(s) chargée(s).");
    }

    /** Les récompenses d'une région, dans l'ordre du fichier ; une récompense mal écrite est dite et ignorée. */
    private List<RewardAction> rewards(ConfigurationSection section, String where) {
        List<RewardAction> rewards = new ArrayList<>();
        for (String key : section == null ? Set.<String>of() : section.getKeys(false)) {
            ConfigurationSection reward = section.getConfigurationSection(key);
            RewardAction.ActionType type = reward == null ? null : RewardAction.ActionType.of(reward.getString("type"));
            String value = reward == null ? null : reward.getString("value");
            if (type == null || value == null) {
                plugin.getLogger().warning(where + key + " : il faut un type (MESSAGE, COMMAND, SOUND, TITLE ou SUBTITLE) et une value, récompense ignorée.");
                continue;
            }
            if (type == RewardAction.ActionType.SOUND && NomsJeu.son(value, plugin.getLogger(), where + key) == null) {
                continue;
            }
            rewards.add(new RewardAction(type, value, (float) reward.getDouble("volume", 1.0), (float) reward.getDouble("pitch", 1.0),
                reward.getInt("fadein", 10), reward.getInt("stay", 70), reward.getInt("fadeout", 20)));
        }
        return rewards;
    }

    // ------------------------------------------------------------------ menu.yml

    private void loadMenu(YamlConfiguration yaml) {
        int size = yaml.getInt("size");
        if (size % 9 != 0 || size < 9 || size > 54) {
            plugin.getLogger().warning("menu.yml, size : " + size + " n'est pas un nombre de cases possible (9, 18, 27, 36, 45 ou 54), "
                + DEFAULT_MENU_SIZE + " prises.");
            size = DEFAULT_MENU_SIZE;
        }

        Map<Integer, MenuItemConfig> items = new HashMap<>();
        ConfigurationSection staticItems = yaml.getConfigurationSection("static-items");
        for (String key : staticItems == null ? Set.<String>of() : staticItems.getKeys(false)) {
            ConfigurationSection item = staticItems.getConfigurationSection(key);
            if (item == null) continue;
            String where = "menu.yml, static-items." + key;
            int slot = item.getInt("slot", -1);
            if (slot < 0 || slot >= size) {
                plugin.getLogger().warning(where + " : la case (slot) doit être entre 0 et " + (size - 1) + ", objet ignoré.");
                continue;
            }
            items.put(slot, new MenuItemConfig(material(item, "material", Material.STONE, where), ChatUtil.colorize(item.getString("name", " ")),
                colored(item, "lore"), item.getString("action")));
        }

        List<Integer> slots = new ArrayList<>();
        for (int slot : yaml.getIntegerList("region-item-slots")) {
            if (slot >= 0 && slot < size) {
                slots.add(slot);
            } else {
                plugin.getLogger().warning("menu.yml, region-item-slots : la case " + slot + " n'est pas dans un menu de " + size + " cases, ignorée.");
            }
        }
        if (slots.isEmpty()) {
            for (int i = 0; i < size; i++) {
                if (!items.containsKey(i)) {
                    slots.add(i);
                }
            }
        }

        menuTitle = ChatUtil.colorize(yaml.getString("title"));
        menuSize = size;
        menuStaticItems = items;
        menuFillerItem = yaml.getBoolean("filler-item.enabled") ? new MenuItemConfig(material(yaml, "filler-item.material",
            Material.BLACK_STAINED_GLASS_PANE, "menu.yml"), ChatUtil.colorize(yaml.getString("filler-item.name")), List.of(), null) : null;
        regionItemSlots = slots;
        extraUndiscoveredLore = colored(yaml, "region-extra-lore.undiscovered");
        extraDiscoveredLore = colored(yaml, "region-extra-lore.discovered");
        clickHint = colored(yaml, "click-hint");
    }

    // ------------------------------------------------------------------ outils de lecture

    /** L'objet écrit à cette clé, {@code absent} si elle manque ; un nom qui n'est pas un objet du jeu est dit et donne une barrière. */
    private Material material(ConfigurationSection section, String key, Material absent, String where) {
        String name = section.getString(key, "");
        if (name.isBlank()) {
            return absent;
        }
        Material material = NomsJeu.materiau(name, plugin.getLogger(), where + "." + key);
        if (material != null && (material.isAir() || !material.isItem())) {
            plugin.getLogger().warning(where + "." + key + " : « " + name + " » n'est pas un objet, une barrière s'affiche à sa place.");
            material = null;
        }
        return material == null ? Material.BARRIER : material;
    }

    private static List<String> colored(ConfigurationSection section, String key) {
        return section.getStringList(key).stream().map(ChatUtil::colorize).toList();
    }

    // ------------------------------------------------------------------ accès

    /** Un texte de la section messages de config.yml (à défaut, celui du jar), couleurs comprises. */
    public String message(String key) {
        return ChatUtil.colorize(config.getString("messages." + key));
    }

    /** Un son de la section sons de config.yml : son, volume, pitch. */
    public ConfigurationSection sound(String key) {
        return config.getConfigurationSection("sons." + key);
    }

    public List<String> getBlacklistedWorlds() {
        return blacklistedWorlds;
    }

    /** Réglages de téléportation vers un joueur. */
    public Teleportation getTeleportation() {
        return teleportation;
    }

    public Map<String, RegionConfig> getRegionConfigs() {
        return regionConfigs;
    }

    public RegionConfig getRegionConfig(String id) {
        return regionConfigs.get(id);
    }

    /** Régions du codex liées à cette région WorldGuard (insensible à la casse), liste vide sinon. */
    public List<RegionConfig> getRegionsByWorldGuardId(String worldGuardRegionId) {
        return regionsByWorldGuardId.getOrDefault(worldGuardRegionId.toLowerCase(Locale.ROOT), List.of());
    }

    /** Mondes (en minuscules) qui contiennent au moins une zone du codex. */
    public Set<String> getCodexWorlds() {
        return codexWorlds;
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

    /** L'objet des cases vides, ou null (menu.yml, filler-item). */
    public MenuItemConfig getMenuFillerItem() {
        return menuFillerItem;
    }

    public List<Integer> getRegionItemSlots() {
        return regionItemSlots;
    }

    /** Lignes ajoutées sous toutes les régions pas encore découvertes (menu.yml, region-extra-lore). */
    public List<String> getExtraUndiscoveredLore() {
        return extraUndiscoveredLore;
    }

    /** Lignes ajoutées sous toutes les régions découvertes (menu.yml, region-extra-lore). */
    public List<String> getExtraDiscoveredLore() {
        return extraDiscoveredLore;
    }

    /** Lignes ajoutées sous un lieu découvert qui a un clic (menu.yml, click-hint). */
    public List<String> getClickHint() {
        return clickHint;
    }
}
