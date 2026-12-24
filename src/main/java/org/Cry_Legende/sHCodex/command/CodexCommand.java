package org.Cry_Legende.sHCodex.command;

import com.google.common.collect.ImmutableList;
import org.Cry_Legende.sHCodex.SHCodex;
import org.Cry_Legende.sHCodex.config.RegionConfig;
import org.bukkit.Bukkit;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.util.StringUtil;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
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
                    sender.sendMessage(plugin.getConfigManager().message("no-permission"));
                    return true;
                }
                try {
                    plugin.getConfigManager().reloadConfigs();
                } catch (IOException | InvalidConfigurationException e) {
                    // fichier invalide : l'ancienne configuration reste active
                    sender.sendMessage(plugin.getConfigManager().message("reload-error").replace("{error}", String.valueOf(e.getMessage())));
                    return true;
                }
                // stats.yml n'est pas relu : c'est un fichier de données, les compteurs en mémoire font foi (une découverte
                // faite pendant la relecture serait effacée)
                sender.sendMessage(plugin.getConfigManager().message("reload"));
                return true;

            case "admin":
                return adminCommand.onCommand(sender, command, label, args);

            default:
                // sous-commande inconnue : le menu, avec les mêmes contrôles que « /codex »
                return openMenu(sender);
        }
    }

    /** « /codex » : le menu, sauf sans la permission ou dans un monde où il est fermé. */
    private boolean openMenu(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.getConfigManager().message("player-only"));
            return true;
        }
        if (!player.hasPermission("shcodex.use")) {
            player.sendMessage(plugin.getConfigManager().message("no-permission"));
            plugin.son(player, "refus");
            return true;
        }
        if (plugin.getConfigManager().getBlacklistedWorlds().contains(player.getWorld().getName())) {
            player.sendMessage(plugin.getConfigManager().message("world-blacklisted"));
            plugin.son(player, "refus");
            return true;
        }
        plugin.getMenuManager().openCodexMenu(player, 0);
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> completions = new ArrayList<>();
            if (sender.hasPermission("shcodex.admin")) {
                completions.add("reload");
                completions.add("admin");
            }
            return StringUtil.copyPartialMatches(args[0], completions, new ArrayList<>());
        }

        if (args.length > 1 && args[0].equalsIgnoreCase("admin") && sender.hasPermission("shcodex.admin")) {
            return adminCommand.onTabComplete(sender, command, alias, args);
        }

        return ImmutableList.of();
    }
}