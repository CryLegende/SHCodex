package org.Cry_Legende.sHCodex.command;

import com.google.common.collect.ImmutableList;
import org.Cry_Legende.sHCodex.SHCodex;
import org.Cry_Legende.sHCodex.config.RegionConfig;
import org.Cry_Legende.sHCodex.network.NetworkCodex;
import org.bukkit.Bukkit;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.util.StringUtil;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CodexCommand implements CommandExecutor, TabCompleter {

    private final SHCodex plugin;
    private final CodexAdminCommand adminCommand;

    public CodexCommand(SHCodex plugin) {
        this.plugin = plugin;
        this.adminCommand = new CodexAdminCommand(plugin);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            return openMenu(sender);
        }

        String subCommand = args[0].toLowerCase(Locale.ROOT);
        switch (subCommand) {
            case "reload":
                if (!sender.hasPermission("shcodex.admin")) {
                    sender.sendMessage(plugin.getConfigManager().getNoPermissionMessage());
                    return true;
                }
                try {
                    plugin.getConfigManager().reloadConfigs();
                } catch (InvalidConfigurationException e) {
                    // fichier invalide : l'ancienne configuration reste active
                    String erreur = String.valueOf(e.getMessage());
                    int fin = erreur.indexOf('\n');
                    sender.sendMessage(plugin.getConfigManager().message("reload-error",
                            "&7&l« &c&lSH &8&l» &7Rien n'a changé, fichier invalide : &c{error}")
                        .replace("{error}", fin < 0 ? erreur : erreur.substring(0, fin)));
                    return true;
                }
                if (plugin.getStatsManager().isSavePending()) {
                    plugin.getStatsManager().saveStatsNow(); // une découverte récente n'est pas encore écrite : elle ne doit pas être perdue par la relecture
                }
                plugin.getStatsManager().loadStats(); // Recharger aussi les stats
                sender.sendMessage(plugin.getConfigManager().getReloadMessage());
                return true;

            case "admin":
                return adminCommand.onCommand(sender, command, label, args);

            case "import":
                if (sender.hasPermission("shcodex.admin")) {
                    importPlayerFiles(sender);
                    return true;
                }
                // sans la permission : comme toute sous-commande inconnue (le menu)

            default:
                // sous-commande inconnue : le menu, avec les mêmes contrôles que « /codex »
                return openMenu(sender);
        }
    }

    /** « /codex » : le menu, sauf sans la permission ou dans un monde où il est fermé. */
    private boolean openMenu(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.getConfigManager().getPlayerOnlyMessage());
            return true;
        }
        if (!player.hasPermission("shcodex.use")) {
            player.sendMessage(plugin.getConfigManager().getNoPermissionMessage());
            plugin.son(player, "refus");
            return true;
        }
        if (plugin.getConfigManager().getBlacklistedWorlds().contains(player.getWorld().getName())) {
            player.sendMessage(plugin.getConfigManager().getWorldBlacklistedMessage());
            plugin.son(player, "refus");
            return true;
        }
        plugin.getMenuManager().openCodexMenu(player, 0);
        return true;
    }

    /** /codex import : copie les découvertes de playerdata/ dans la base du réseau, sans rien écraser. */
    private void importPlayerFiles(CommandSender sender) {
        NetworkCodex network = plugin.getNetwork();
        if (network == null) {
            sender.sendMessage(plugin.getConfigManager().adminMessage("import-no-network",
                "&7&l« &c&lSH &8&l» &7Cette commande demande le &cmode réseau &7(SHNetwork installé et base joignable)."));
            return;
        }
        network.importFolder(new File(plugin.getDataFolder(), "playerdata"), result -> sender.sendMessage(result == null
            ? plugin.getConfigManager().adminMessage("import-failed",
                "&7&l« &c&lSH &8&l» &7L'importation a échoué, &cvérifiez la console&7.")
            : plugin.getConfigManager().adminMessage("import-done",
                    "&7&l« &a&lSH &8&l» &7Importation terminée : &a{imported} &7région(s) ajoutée(s) pour &a{players} &7joueur(s), &a{present} &7déjà présente(s).")
                .replace("{imported}", String.valueOf(result[0]))
                .replace("{present}", String.valueOf(result[1]))
                .replace("{players}", String.valueOf(result[2]))));
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> completions = new ArrayList<>();
            if (sender.hasPermission("shcodex.admin")) {
                completions.add("reload");
                completions.add("admin");
                if (plugin.getNetwork() != null) {
                    completions.add("import");
                }
            }
            return StringUtil.copyPartialMatches(args[0], completions, new ArrayList<>());
        }

        if (args.length > 1 && args[0].equalsIgnoreCase("admin") && sender.hasPermission("shcodex.admin")) {
            return adminCommand.onTabComplete(sender, command, alias, args);
        }

        return ImmutableList.of();
    }
}