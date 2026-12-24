package org.Cry_Legende.sHCodex.playerdata;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerData {
    // Key: regionId (String), Value: timestamp of discovery (Long)
    // Concurrente : modifiée sur le thread principal, copiée par la sauvegarde asynchrone et lue par PlaceholderAPI
    private final Map<String, Long> discoveredRegions;

    public PlayerData() {
        this.discoveredRegions = new ConcurrentHashMap<>();
    }

    public PlayerData(Map<String, Long> discoveredRegions) {
        this.discoveredRegions = new ConcurrentHashMap<>(discoveredRegions); // Copie pour éviter modif externe
    }

    public boolean hasDiscovered(String regionId) {
        return discoveredRegions.containsKey(regionId);
    }

    /** @return vrai si la région vient d'être découverte, faux si elle l'était déjà (un seul appelant la gagne) */
    public boolean discoverRegion(String regionId) {
        return discoveredRegions.putIfAbsent(regionId, System.currentTimeMillis()) == null;
    }

    /** @return vrai si la région était découverte */
    public boolean undiscoverRegion(String regionId) { // Pour des besoins d'admin/debug
        return discoveredRegions.remove(regionId) != null;
    }

    public Long getDiscoveryTimestamp(String regionId) {
        return discoveredRegions.get(regionId);
    }

    public Map<String, Long> getDiscoveredRegionsWithTimestamps() {
        return new HashMap<>(discoveredRegions); // Retourne une copie de la map
    }

    public int getDiscoveredCount() {
        return discoveredRegions.size();
    }

    /** Combien de ces régions sont découvertes : une région retirée de regions.yml (fin d'une fête) n'est plus comptée. */
    public int countAmong(Collection<String> regionIds) {
        int count = 0;
        for (String regionId : regionIds) {
            if (discoveredRegions.containsKey(regionId)) count++;
        }
        return count;
    }

    /** Toutes ces régions sont-elles déjà découvertes ? */
    public boolean hasDiscoveredAll(Collection<String> regionIds) {
        return discoveredRegions.keySet().containsAll(regionIds);
    }
}
