package com.discordlink.commands;

import com.discordlink.core.DiscordLinkPlugin;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.ChatColor;

public class LinkCommand implements CommandExecutor {

    private final DiscordLinkPlugin plugin;

    public LinkCommand(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }

        Player player = (Player) sender;

        if (plugin.getLinkManager().isLinked(player.getUniqueId())) {
            String discordId = plugin.getLinkManager().getDiscordId(player.getUniqueId());
            String discordName = "Discord User";

            if (plugin.getDiscordManager().getJda() != null) {
                net.dv8tion.jda.api.entities.User user = plugin.getDiscordManager().getJda().getUserById(discordId);
                if (user != null) {
                    discordName = user.getName();
                }
            }

            TextComponent message = new TextComponent("You are already linked with ");
            message.setColor(ChatColor.GRAY);

            TextComponent nameComp = new TextComponent(discordName);
            nameComp.setColor(ChatColor.BLUE);
            nameComp.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/unlink"));
            nameComp.setHoverEvent(
                    new HoverEvent(HoverEvent.Action.SHOW_TEXT, new ComponentBuilder("Click to unlink").create()));

            message.addExtra(nameComp);
            player.spigot().sendMessage(message);
            return true;
        }

        if (plugin.getConfigManager().getClientId() == null
                || plugin.getConfigManager().getClientId().contains("HERE")) {
            player.sendMessage(ChatColor.RED + "System is not fully configured yet (OAuth2 settings missing).");
            return true;
        }

        String token = plugin.getLinkManager().generateCode(player.getUniqueId());
        String baseUrl = plugin.getConfigManager().getConfig().getString("link.base_url", "http://ageofmc.com:8080");
        if (baseUrl.contains("localhost")) {
            baseUrl = baseUrl.replace("localhost", plugin.getServerIp());
        }
        String url = baseUrl + "/verify?token=" + token;

        player.sendMessage(ChatColor.DARK_GRAY + "----------------------------------------");
        player.sendMessage(ChatColor.AQUA + "" + ChatColor.BOLD + "Discord Account Link");
        player.sendMessage("");

        TextComponent linkMsg = new TextComponent("[Click Here to Link Account]");
        linkMsg.setColor(ChatColor.GREEN);
        linkMsg.setClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url));
        linkMsg.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                new ComponentBuilder("Click to open validation page").create()));

        player.spigot().sendMessage(linkMsg);

        player.sendMessage("");
        player.sendMessage(ChatColor.GRAY + "Link expires in 5 minutes.");
        player.sendMessage(ChatColor.DARK_GRAY + "----------------------------------------");

        return true;
    }
}
