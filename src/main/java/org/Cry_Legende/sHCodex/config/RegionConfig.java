package org.Cry_Legende.sHCodex.config;

import java.util.List;

/**
 * Un lieu du codex (regions.yml).
 *
 * @param clickIf condition du clic, vide = toujours
 * @param secret  fin de l'histoire selon la quête secrète liée, ou null
 */
public record RegionConfig(String id, String worldName, String displayName, MenuItemConfig undiscoveredItem, MenuItemConfig discoveredItem,
                           List<RewardAction> rewards, String clickIf, Secret secret) {

    /** Fin de l'histoire d'un lieu : {@code done} si {@code doneIf} est rempli, sinon {@code otherwise}. */
    public record Secret(String doneIf, List<String> done, List<String> otherwise) {
    }
}
