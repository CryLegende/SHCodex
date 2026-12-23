package org.Cry_Legende.sHCodex.config;

import java.util.List;

public class RegionConfig {
    private final String id;
    private final String worldGuardRegionId;
    private final String worldName;
    private final String displayName;
    private final MenuItemConfig undiscoveredItem;
    private final MenuItemConfig discoveredItem;
    private final List<RewardAction> rewards;
    // Condition du clic (vide = toujours) et fin de l'histoire selon la quête secrète liée
    private final String clickIf;
    private final Secret secret;

    /** Fin de l'histoire d'un lieu : {@code done} si {@code doneIf} est rempli, sinon {@code otherwise}. */
    public record Secret(String doneIf, List<String> done, List<String> otherwise) {
    }

    public RegionConfig(String id, String worldGuardRegionId, String worldName, String displayName,
                        MenuItemConfig undiscoveredItem, MenuItemConfig discoveredItem, List<RewardAction> rewards,
                        String clickIf, Secret secret) {
        this.id = id;
        this.worldGuardRegionId = worldGuardRegionId;
        this.worldName = worldName;
        this.displayName = displayName;
        this.undiscoveredItem = undiscoveredItem;
        this.discoveredItem = discoveredItem;
        this.rewards = rewards;
        this.clickIf = clickIf;
        this.secret = secret;
    }

    public String getClickIf() {
        return clickIf;
    }

    public Secret getSecret() {
        return secret;
    }

    public String getId() {
        return id;
    }

    public String getWorldGuardRegionId() {
        return worldGuardRegionId;
    }

    public String getWorldName() {
        return worldName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public MenuItemConfig getUndiscoveredItem() {
        return undiscoveredItem;
    }

    public MenuItemConfig getDiscoveredItem() {
        return discoveredItem;
    }

    public List<RewardAction> getRewards() {
        return rewards;
    }
}
