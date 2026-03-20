package com.discordlink.commands;

import com.discordlink.core.DiscordLinkPlugin;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class LinkStatusCommand implements CommandExecutor {

    private final DiscordLinkPlugin plugin;

    public LinkStatusCommand(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }

        Player player = (Player) sender;

        if (!plugin.isConfigured()) {
            if (player.hasPermission("rapor.admin")) {
                player.sendMessage(plugin.getMessageManager().getMessage("general.not_configured_admin"));
            } else {
                player.sendMessage(plugin.getMessageManager().getMessage("general.not_configured_player"));
            }
            return true;
        }

        if (plugin.getLinkManager().isLinked(player.getUniqueId())) {
            String discordId = plugin.getLinkManager().getDiscordId(player.getUniqueId());
            player.sendMessage(plugin.getMessageManager().getMessage("link.success")); // Using general success or
                                                                                       // creating specific
            player.sendMessage(ChatColor.GRAY + "Discord: " + ChatColor.WHITE + discordId);
            player.sendMessage(ChatColor.GRAY + "To unlink: " + ChatColor.WHITE + "/unlink");
        } else {
            player.sendMessage(plugin.getMessageManager().getMessage("link.not_linked"));
            player.sendMessage(
                    ChatColor.GRAY + "Get code from Discord (!link) and use " + ChatColor.WHITE + "/linkcode <code>");
        }

        return true;
    }
}
