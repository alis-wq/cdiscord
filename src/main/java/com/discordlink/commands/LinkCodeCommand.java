package com.discordlink.commands;

import com.discordlink.core.DiscordLinkPlugin;
import net.dv8tion.jda.api.EmbedBuilder;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.awt.Color;
import java.time.Instant;

public class LinkCodeCommand implements CommandExecutor {

    private final DiscordLinkPlugin plugin;

    public LinkCodeCommand(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }

        Player player = (Player) sender;

        // Check if already linked
        if (plugin.getLinkManager().isLinked(player.getUniqueId())) {
            String discordId = plugin.getLinkManager().getDiscordId(player.getUniqueId());
            player.sendMessage(plugin.getMessageManager().getMessage("link.already_linked"));
            player.sendMessage(ChatColor.GRAY + "Discord ID: " + ChatColor.WHITE + discordId);
            player.sendMessage(ChatColor.GRAY + "To unlink: " + ChatColor.WHITE + "/unlink");
            return true;
        }

        if (!plugin.isConfigured()) {
            if (player.hasPermission("rapor.admin")) {
                player.sendMessage(plugin.getMessageManager().getMessage("general.not_configured_admin"));
            } else {
                player.sendMessage(plugin.getMessageManager().getMessage("general.not_configured_player"));
            }
            return true;
        }

        if (args.length != 1) {
            player.sendMessage(plugin.getMessageManager().getMessage("general.invalid_usage").replace("{usage}",
                    "/linkcode <code>"));
            return true;
        }

        String code = args[0];

        if (code.length() != 6) {
            player.sendMessage(plugin.getMessageManager().getMessage("link.invalid_code"));
            player.sendMessage(ChatColor.GRAY + "Example: " + ChatColor.WHITE + "/linkcode ABC123");
            return true;
        }

        String discordId = plugin.getLinkManager().getCodeOwner(code);
        if (discordId == null) {
            player.sendMessage(plugin.getMessageManager().getMessage("link.code_not_found"));
            player.sendMessage(ChatColor.GRAY + "Get a new code from Discord: !link");
            return true;
        }

        // Check if Discord account is already linked (to someone else)
        if (plugin.getLinkManager().isDiscordLinked(discordId)) {
            player.sendMessage(ChatColor.RED + "❌ This Discord account is already linked!");
            return true;
        }

        // Link accounts
        plugin.getLinkManager().linkAccount(player.getUniqueId(), discordId);
        plugin.getLinkManager().removeCode(discordId); // Clear code

        // Success Message
        player.sendMessage(plugin.getMessageManager().getMessage("link.success_linked"));
        player.sendMessage(ChatColor.GRAY + "Discord ID: " + ChatColor.WHITE + discordId);

        // Send DM
        EmbedBuilder dmEmbed = new EmbedBuilder();
        dmEmbed.setTitle(plugin.getConfig().getString("embed.title"));
        dmEmbed.setDescription("Your Discord and Minecraft accounts are now linked!");
        dmEmbed.setColor(
                plugin.getMessageManager().parseHexColorToAwt(plugin.getConfig().getString("embed.color", "#2C8888")));
        dmEmbed.setThumbnail("https://minotar.net/helm/" + player.getName() + "/100.png");
        dmEmbed.setFooter("MC: " + player.getName());
        dmEmbed.setTimestamp(Instant.now());

        plugin.getDiscordManager().sendDirectMessage(discordId, dmEmbed);

        // Log
        String discordTag = plugin.getDiscordManager().getUserMention(discordId);

        plugin.getDiscordManager().sendLogMessage(
                "📝 Account Link",
                "MC: " + player.getName() + " | Discord: " + discordTag,
                Color.BLUE,
                "Code: " + code);

        return true;
    }
}
