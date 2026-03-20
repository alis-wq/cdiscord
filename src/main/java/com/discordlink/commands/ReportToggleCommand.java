package com.discordlink.commands;

import com.discordlink.core.DiscordLinkPlugin;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class ReportToggleCommand implements CommandExecutor {
    private final DiscordLinkPlugin plugin;

    public ReportToggleCommand(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player))
            return true;
        Player player = (Player) sender;
        plugin.getReportScoreboard().toggleScoreboard(player);
        return true;
    }
}
