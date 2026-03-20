package com.discordlink.commands;

import com.discordlink.core.DiscordLinkPlugin;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * /raporbildirim — Toggle ticket notifications for admins.
 */
public class TicketNotifyCommand implements CommandExecutor {

    private final DiscordLinkPlugin plugin;

    public TicketNotifyCommand(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("§cBu komut sadece oyuncular tarafından kullanılabilir!");
            return true;
        }

        Player player = (Player) sender;

        if (!player.hasPermission("rapor.admin")) {
            player.sendMessage("§cBu komutu kullanma yetkiniz yok!");
            return true;
        }

        boolean nowMuted = plugin.getReportManager().toggleMuteAdmin(player.getUniqueId());

        if (nowMuted) {
            player.sendMessage("§c🔕 Ticket bildirimleri kapatıldı. Yeni ticketlardan haberdar olmayacaksınız.");
        } else {
            player.sendMessage("§a🔔 Ticket bildirimleri açıldı. Yeni ticketlar size bildirilecek.");
        }

        return true;
    }
}
