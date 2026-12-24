package org.Cry_Legende.sHCodex.command;

import org.Cry_Legende.sHCodex.SHCodex;
import org.Cry_Legende.sHCodex.config.RegionConfig;
import org.Cry_Legende.sHCodex.playerdata.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.util.StringUtil;
import org.jetbrains.annotations.NotNull;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public class CodexAdminCommand {

    private final SHCodex plugin;

    public CodexAdminCommand(SHCodex plugin) {
        this.plugin = plugin;
    }

    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("shcodex.admin")) {
            sender.sendMessage(plugin.getConfigManager().message("no-permission"));
            return true;
        }

        if (args.length < 3) {
            sender.sendMessage(plugin.getConfigManager().message("admin.usage"));
            return true;
        }

        String playerName = args[1];
        OfflinePlayer target = resolveTarget(playerName);

        if (!target.hasPlayedBefore() && !target.isOnline()) {
            sender.sendMessage(plugin.getConfigManager().message("admin.player-not-found").replace("{player}", playerName));
            return true;
        }

        // Un joueur hors ligne résolu par son UUID n'a pas toujours son pseudo en cache : on garde celui qui a été tapé
        String targetName = target.getName() != null ? target.getName() : playerName;

        plugin.getPlayerDataManager().loadPlayerData(target.getUniqueId()); // S'assure que les données (même offline) sont chargées
        PlayerData playerData = plugin.getPlayerDataManager().getPlayerData(target.getUniqueId());

        String action = args[2].toLowerCase(Locale.ROOT);

        switch (action) {
            case "list":
                handleList(sender, targetName, playerData);
                break;

            case "unlock":
                handleUnlock(sender, target, targetName, playerData, args);
                break;

            case "lock":
                handleLock(sender, target, targetName, playerData, args);
                break;

            default:
                sender.sendMessage(plugin.getConfigManager().message("admin.usage"));
                break;
        }

        if (!target.isOnline()) { // Décharge les données si le joueur était offline
            plugin.getPlayerDataManager().unloadPlayerData(target.getUniqueId());
        }

        return true;
    }

    /**
     * Résout le joueur visé sans requête Mojang. Bukkit.getOfflinePlayer(String) interroge Mojang sur le fil principal quand
     * le pseudo n'est pas en cache (gels de plusieurs secondes) et rend l'UUID premium des comptes originaux, alors que le
     * serveur range tous les joueurs sous leur UUID hors ligne (md5 de "OfflinePlayer:" + pseudo).
     */
    private OfflinePlayer resolveTarget(String playerName) {
        Player online = Bukkit.getPlayerExact(playerName);
        if (online != null) {
            return online;
        }
        // Déjà venu et encore dans le cache de pseudos : son vrai UUID, celui d'un joueur Bedrock compris (jamais de requête réseau)
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(playerName);
        if (cached != null && cached.hasPlayedBefore()) {
            return cached;
        }
        // Le cache rétablit la casse exacte, qui change l'UUID hors ligne
        String exactName = cached != null && cached.getName() != null ? cached.getName() : playerName;
        return Bukkit.getOfflinePlayer(UUID.nameUUIDFromBytes(("OfflinePlayer:" + exactName).getBytes(StandardCharsets.UTF_8)));
    }

    private void handleList(CommandSender sender, String playerName, PlayerData playerData) {
        Map<String, RegionConfig> allRegions = plugin.getConfigManager().getRegionConfigs();
        int discoveredCount = playerData.countAmong(allRegions.keySet());
        int totalCount = allRegions.size();

        String header = plugin.getConfigManager().message("admin.list-header")
            .replace("{player}", playerName)
            .replace("{discovered}", String.valueOf(discoveredCount))
            .replace("{total}", String.valueOf(totalCount));
        sender.sendMessage(header);

        allRegions.values().stream()
            .sorted(Comparator.comparing(RegionConfig::id, String.CASE_INSENSITIVE_ORDER))
            .forEach(region -> {
                String message;
                if (playerData.hasDiscovered(region.id())) {
                    message = plugin.getConfigManager().message("admin.list-format-discovered");
                } else {
                    message = plugin.getConfigManager().message("admin.list-format-undiscovered");
                }
                sender.sendMessage(message.replace("{region_name}", region.displayName()));
            });
    }

    private void handleUnlock(CommandSender sender, OfflinePlayer target, String targetName, PlayerData playerData, String[] args) {
        if (args.length < 4) {
            sender.sendMessage(plugin.getConfigManager().message("admin.usage"));
            return;
        }
        String regionId = args[3];
        RegionConfig regionConfig = plugin.getConfigManager().getRegionConfig(regionId);

        if (regionConfig == null) {
            sender.sendMessage(plugin.getConfigManager().message("admin.region-not-found").replace("{region_id}", regionId));
            return;
        }

        // découverte et test d'un seul coup : si le joueur entre dans la zone au même moment, un seul des deux compte
        if (!playerData.discoverRegion(regionId)) {
            sender.sendMessage(plugin.getConfigManager().message("admin.already-unlocked")
                .replace("{player}", targetName)
                .replace("{region_name}", regionConfig.displayName()));
            return;
        }

        plugin.getStatsManager().incrementDiscoveryCount(regionId);
        plugin.getPlayerDataManager().savePlayerData(target.getUniqueId()); // Sauvegarde immédiate
        plugin.getStatsManager().saveStats(); // Sauvegarde immédiate

        sender.sendMessage(plugin.getConfigManager().message("admin.unlock-success")
            .replace("{player}", targetName)
            .replace("{region_name}", regionConfig.displayName()));
    }

    private void handleLock(CommandSender sender, OfflinePlayer target, String targetName, PlayerData playerData, String[] args) {
        if (args.length < 4) {
            sender.sendMessage(plugin.getConfigManager().message("admin.usage"));
            return;
        }
        String regionId = args[3];
        RegionConfig regionConfig = plugin.getConfigManager().getRegionConfig(regionId);

        if (regionConfig == null) {
            sender.sendMessage(plugin.getConfigManager().message("admin.region-not-found").replace("{region_id}", regionId));
            return;
        }

        if (!playerData.undiscoverRegion(regionId)) {
            sender.sendMessage(plugin.getConfigManager().message("admin.not-yet-unlocked")
                .replace("{player}", targetName)
                .replace("{region_name}", regionConfig.displayName()));
            return;
        }

        plugin.getStatsManager().decrementDiscoveryCount(regionId);
        plugin.getPlayerDataManager().savePlayerData(target.getUniqueId()); // Sauvegarde immédiate
        plugin.getStatsManager().saveStats(); // Sauvegarde immédiate

        sender.sendMessage(plugin.getConfigManager().message("admin.lock-success")
            .replace("{player}", targetName)
            .replace("{region_name}", regionConfig.displayName()));
    }

    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        List<String> completions = new ArrayList<>();

        // args[0] is "admin", so we start at args[1] which is index 1 of the original array
        int subIndex = args.length - 2;

        if (subIndex == 0) { // Complétion du nom du joueur: /codex admin <player>
            List<String> names = Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
            return StringUtil.copyPartialMatches(args[1], names, new ArrayList<>());
        }

        if (subIndex == 1) { // Complétion de l'action: /codex admin player <action>
            List<String> actions = Arrays.asList("list", "unlock", "lock");
            return StringUtil.copyPartialMatches(args[2], actions, new ArrayList<>());
        }

        if (subIndex == 2 && (args[2].equalsIgnoreCase("unlock") || args[2].equalsIgnoreCase("lock"))) { // Complétion de la région
            List<String> regionIds = new ArrayList<>(plugin.getConfigManager().getRegionConfigs().keySet());
            return StringUtil.copyPartialMatches(args[3], regionIds, new ArrayList<>());
        }

        return completions;
    }
}
