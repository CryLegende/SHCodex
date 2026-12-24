package org.Cry_Legende.sHCodex.placeholder;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.Cry_Legende.sHCodex.SHCodex;
import org.Cry_Legende.sHCodex.config.RegionConfig;
import org.Cry_Legende.sHCodex.playerdata.PlayerData;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public class SHCodexExpansion extends PlaceholderExpansion {

    private final SHCodex plugin;

    public SHCodexExpansion(SHCodex plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "shcodex";
    }

    @Override
    public @NotNull String getAuthor() {
        return String.join(", ", plugin.getPluginMeta().getAuthors());
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true; // Permet de ne pas devoir recharger PAPI pour que les placeholders soient actifs
    }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        Map<String, RegionConfig> regions = plugin.getConfigManager().getRegionConfigs();
        if (params.equalsIgnoreCase("total_count")) {
            return String.valueOf(regions.size());
        }
        if (params.startsWith("name_")) { // %shcodex_name_<region_id>%
            RegionConfig region = regions.get(params.substring("name_".length()));
            return region == null ? "" : region.displayName();
        }

        // Ce qui suit dépend du joueur : vide s'il n'est pas connecté, ou pas encore chargé
        PlayerData playerData = player == null ? null : plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        if (params.equalsIgnoreCase("discovered_count")) {
            return playerData == null ? "" : String.valueOf(playerData.countAmong(regions.keySet()));
        }
        if (params.startsWith("is_discovered_")) {
            // Un lieu qui n'est pas dans regions.yml n'est ni découvert ni à découvrir
            String regionId = params.substring("is_discovered_".length());
            return playerData == null || !regions.containsKey(regionId) ? "" : String.valueOf(playerData.hasDiscovered(regionId));
        }
        return null; // Placeholder non reconnu
    }
}
