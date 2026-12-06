package org.Cry_Legende.sHCodex.listener;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.ApplicableRegionSet;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import com.sk89q.worldguard.protection.regions.RegionContainer;
import com.sk89q.worldguard.protection.regions.RegionQuery;
import me.clip.placeholderapi.PlaceholderAPI;
import org.Cry_Legende.sHCodex.SHCodex;
import org.Cry_Legende.sHCodex.config.ConfigManager;
import org.Cry_Legende.sHCodex.config.RegionConfig;
import org.Cry_Legende.sHCodex.config.RewardAction;
import org.Cry_Legende.sHCodex.playerdata.PlayerData;
import org.Cry_Legende.sHCodex.util.ChatUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class PlayerRegionListener implements Listener {

    private final SHCodex plugin;

    public PlayerRegionListener(SHCodex plugin) {
        this.plugin = plugin;
    }

    /**
     * Téléportation qui arrive sur un autre joueur (/tpa, /tpahere : la position d'arrivée est celle d'un joueur, à
     * « teleportation.rayon » blocs près) dans une zone du codex que le voyageur n'a pas encore découverte : refusée,
     * il doit y aller à pied. Les warps, le spawn, l'île et la téléportation du /codex ne visent pas un joueur, et leurs
     * causes (COMMAND pour /warp) restent hors de « teleportation.causes ».
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        ConfigManager cfg = plugin.getConfigManager();
        ConfigManager.Teleportation settings = cfg.getTeleportation();
        if (!settings.bloquerVersJoueur() || !settings.causes().contains(event.getCause().name())) {
            return;
        }
        Player player = event.getPlayer();
        Location to = event.getTo();
        if (to == null || to.getWorld() == null || !cfg.getCodexWorlds().contains(to.getWorld().getName().toLowerCase(Locale.ROOT))
                || player.hasPermission("shcodex.teleportation.libre")) {
            return; // un monde sans zone du codex (les îles) n'a rien à protéger : pas de recherche de joueur
        }
        double radius = settings.rayon();
        double r2 = radius * radius;
        List<Player> hosts = new ArrayList<>();
        // seuls les joueurs proches du point d'arrivée : pas tous ceux du monde
        for (Player other : to.getWorld().getNearbyPlayers(to, radius)) {
            if (!other.equals(player) && other.getLocation().distanceSquared(to) <= r2) {
                hosts.add(other);
            }
        }
        if (hosts.isEmpty()) {
            return;
        }
        PlayerData playerData = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        if (playerData == null) {
            return;
        }
        for (RegionConfig zone : zonesAt(to)) {
            if (!playerData.hasDiscovered(zone.getId()) && canDiscover(player, zone)) {
                event.setCancelled(true);
                player.sendMessage(cfg.message("teleportation-voyageur",
                        "&7&l« &c&lSH &8&l» &7Ce lieu du &c/codex&7 n'est pas encore découvert, il faut le rejoindre &cà pied&7."));
                String host = cfg.message("teleportation-hote",
                        "&7&l« &c&lSH &8&l» &c{player} &7n'a pas encore découvert ce lieu du &c/codex&7, emmenez-le &cà pied&7.")
                        .replace("{player}", player.getName());
                hosts.forEach(h -> h.sendMessage(host));
                return;
            }
        }
    }

    /** Zones du codex (regions.yml) qui contiennent ce point. */
    private List<RegionConfig> zonesAt(Location loc) {
        RegionQuery query = WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery();
        ApplicableRegionSet applicable = query.getApplicableRegions(BukkitAdapter.adapt(loc));
        String worldName = loc.getWorld().getName();
        List<RegionConfig> out = new ArrayList<>();
        for (ProtectedRegion wgRegion : applicable) {
            for (RegionConfig regionConfig : plugin.getConfigManager().getRegionsByWorldGuardId(wgRegion.getId())) {
                if (worldName.equalsIgnoreCase(regionConfig.getWorldName())) {
                    out.add(regionConfig);
                }
            }
        }
        return out;
    }

    private static boolean canDiscover(Player player, RegionConfig zone) {
        return player.hasPermission("shcodex.discover." + zone.getId()) || player.hasPermission("shcodex.discover.*");
    }

    // MONITOR + ignoreCancelled : on lit la position d'arrivée, valable seulement si le déplacement a bien lieu
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();

        if (to == null || (from.getBlockX() == to.getBlockX() && from.getBlockY() == to.getBlockY() && from.getBlockZ() == to.getBlockZ())) {
            return; // Le joueur n'a pas changé de bloc
        }

        ConfigManager cfg = plugin.getConfigManager();
        Player player = event.getPlayer();
        String worldName = to.getWorld() != null ? to.getWorld().getName() : player.getWorld().getName();
        if (!cfg.getCodexWorlds().contains(worldName.toLowerCase(Locale.ROOT))) {
            return; // monde sans zone du codex (les îles, la plupart du temps) : rien à demander à WorldGuard
        }

        PlayerData playerData = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        if (playerData == null) {
            return; // Données pas encore chargées, on ignore
        }
        // Tout est déjà découvert : inutile d'interroger WorldGuard à chaque bloc
        Map<String, RegionConfig> regionConfigs = cfg.getRegionConfigs();
        if (playerData.getDiscoveredCount() >= regionConfigs.size() && playerData.hasDiscoveredAll(regionConfigs.keySet())) {
            return;
        }

        RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
        RegionQuery query = container.createQuery();
        // Position d'arrivée : pendant l'événement, player.getLocation() est encore le bloc de départ
        ApplicableRegionSet applicableRegions = query.getApplicableRegions(BukkitAdapter.adapt(to));

        for (ProtectedRegion wgRegion : applicableRegions) {
            for (RegionConfig regionConfig : cfg.getRegionsByWorldGuardId(wgRegion.getId())) {
                String codexRegionId = regionConfig.getId();

                if (worldName.equalsIgnoreCase(regionConfig.getWorldName())
                        && !playerData.hasDiscovered(codexRegionId) // le cas courant (zone déjà découverte) ne coûte rien de plus
                        && (player.hasPermission("shcodex.discover." + codexRegionId) || player.hasPermission("shcodex.discover.*"))
                        && playerData.discoverRegion(codexRegionId)) { // une seule découverte, même si deux fils s'y trouvent
                    plugin.getStatsManager().incrementDiscoveryCount(codexRegionId);
                    plugin.getStatsManager().saveStats();
                    // Le fichier du joueur suit le compteur : sans cela, un arrêt brutal ferait perdre la
                    // découverte (récompensée et comptée une seconde fois à la reconnexion)
                    // (en mode réseau : écrit en base, ligne par ligne, et les autres serveurs sont prévenus)
                    plugin.getPlayerDataManager().regionDiscovered(player.getUniqueId(), codexRegionId);

                    giveRewards(player, regionConfig);
                }
            }
        }
    }

    /**
     * Les récompenses sont jouées sur le fil principal : leurs commandes passent par la console, qui n'est pas faite pour
     * être appelée depuis le fil d'un monde ou d'une région, et leurs messages gardent leur ordre.
     */
    private void giveRewards(Player player, RegionConfig regionConfig) {
        if (plugin.onServerThread()) {
            executeRewards(player, regionConfig);
        } else if (plugin.isEnabled()) {
            plugin.getServer().getScheduler().runTask(plugin, () -> executeRewards(player, regionConfig));
        }
    }

    private void executeRewards(Player player, RegionConfig regionConfig) {
        boolean papi = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");
        for (RewardAction action : regionConfig.getRewards()) {
            String value = action.getValue();

            if (papi) {
                value = PlaceholderAPI.setPlaceholders(player, value);
            }

            value = value.replace("{player}", player.getName())
                .replace("{region_name}", regionConfig.getDisplayName())
                .replace("{region_id}", regionConfig.getId());

            switch (action.getType()) {
                case MESSAGE:
                    player.sendMessage(ChatUtil.colorize(value));
                    break;
                case COMMAND:
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), value);
                    break;
                case SOUND:
                    Sound sound = ConfigManager.sound(value);
                    if (sound != null) {
                        player.playSound(player.getLocation(), sound, action.getVolume(), action.getPitch());
                    } else {
                        plugin.getLogger().warning("Invalid sound name in rewards for region " + regionConfig.getId() + ": " + value);
                    }
                    break;
                case TITLE:
                case SUBTITLE:
                    String title = "";
                    String subtitle = "";
                    if (value.contains(";")) {
                        String[] parts = value.split(";", 2);
                        title = parts[0];
                        subtitle = parts[1];
                    } else {
                        if (action.getType() == RewardAction.ActionType.TITLE) title = value;
                        else subtitle = value;
                    }
                    player.showTitle(Title.title(ChatUtil.component(title), ChatUtil.component(subtitle),
                        Title.Times.times(ticks(action.getFadeIn()), ticks(action.getStay()), ticks(action.getFadeOut()))));
                    break;
            }
        }
    }

    private static Duration ticks(int ticks) {
        return Duration.ofMillis(ticks * 50L);
    }
}
