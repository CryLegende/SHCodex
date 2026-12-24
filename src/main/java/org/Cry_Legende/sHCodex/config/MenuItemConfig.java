package org.Cry_Legende.sHCodex.config;

import org.bukkit.Material;

import java.util.List;

/**
 * Un objet du menu.
 *
 * @param action ce que fait un clic : « COMMAND:<commande> », CLOSE, NEXT_PAGE, PREVIOUS_PAGE, ou null
 */
public record MenuItemConfig(Material material, String name, List<String> lore, String action) {
}
