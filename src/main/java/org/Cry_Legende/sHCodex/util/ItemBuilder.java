package org.Cry_Legende.sHCodex.util;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/**
 * Objet de menu. Le nom et les lignes passent par {@code setDisplayName} et {@code setLore} (textes à l'ancienne mode) :
 * ce sont les seuls appels qui posent explicitement « pas d'italique » sur chaque morceau coloré, comme le menu l'a
 * toujours eu ; un composant Adventure sans ces réglages s'afficherait en italique.
 */
@SuppressWarnings("deprecation")
public class ItemBuilder {

    private final ItemStack itemStack;
    private final ItemMeta itemMeta;

    public ItemBuilder(Material material) {
        this.itemStack = new ItemStack(material);
        this.itemMeta = itemStack.getItemMeta();
    }

    public ItemBuilder setName(String name) {
        if (name != null) {
            itemMeta.setDisplayName(ChatUtil.colorize(name));
        }
        return this;
    }

    public ItemBuilder setLore(List<String> lore) {
        if (lore != null && !lore.isEmpty()) {
            List<String> coloredLore = new ArrayList<>(lore.size());
            for (String line : lore) {
                coloredLore.add(ChatUtil.colorize(line));
            }
            itemMeta.setLore(coloredLore);
        }
        return this;
    }

    public <T, Z> ItemBuilder addPersistentData(NamespacedKey key, PersistentDataType<T, Z> type, Z value) {
        itemMeta.getPersistentDataContainer().set(key, type, value);
        return this;
    }

    public ItemStack build() {
        // Icône d'un lieu : pas de lignes du jeu (dégâts d'une épée, contenu d'un seau…) sous le texte
        itemMeta.addItemFlags(org.bukkit.inventory.ItemFlag.values());
        itemStack.setItemMeta(itemMeta);
        return itemStack;
    }
}
