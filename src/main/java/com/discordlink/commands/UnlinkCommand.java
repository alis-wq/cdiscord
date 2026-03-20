package com.discordlink.commands;

import com.discordlink.core.DiscordLinkPlugin;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.awt.Color;

public class UnlinkCommand implements CommandExecutor {

    private final DiscordLinkPlugin plugin;

    public UnlinkCommand(DiscordLinkPlugin plugin) {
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

        if (!plugin.getLinkManager().isLinked(player.getUniqueId())) {
            player.sendMessage(plugin.getMessageManager().getMessage("link.not_linked"));
            player.sendMessage(
                    ChatColor.GRAY + "Use " + ChatColor.WHITE + "/linkcode <code>" + ChatColor.GRAY + " to link.");
            return true;
        }

        String discordId = plugin.getLinkManager().getDiscordId(player.getUniqueId());

        plugin.getLinkManager().unlinkAccount(player.getUniqueId());
        plugin.getLinkManager().removeCode(discordId); // Clear any pending codes just in case, though unlink usually
                                                       // implies we are done.

        player.sendMessage(plugin.getMessageManager().getMessage("link.unlink_success"));

        // Log
        plugin.getDiscordManager().sendLogMessage(
                "🔓 Unlink",
                "Player unlinked: " + player.getName(),
                Color.YELLOW,
                "Discord ID: " + discordId);

        return true;
    }
}
