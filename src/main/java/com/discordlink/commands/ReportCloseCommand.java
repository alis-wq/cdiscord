package com.discordlink.commands;

import com.discordlink.core.DiscordLinkPlugin;
import com.discordlink.managers.Report;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class ReportCloseCommand implements CommandExecutor {
    private final DiscordLinkPlugin plugin;

    public ReportCloseCommand(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player))
            return true;
        Player player = (Player) sender;

        Report report = null;
        // Check for confirmation flag and Report ID
        boolean confirmed = false;
        Integer targetId = null;

        for (String arg : args) {
            if (arg.equalsIgnoreCase("--confirm")) {
                confirmed = true;
            } else {
                try {
                    targetId = Integer.parseInt(arg);
                } catch (NumberFormatException ignored) {
                }
            }
        }

        if (targetId != null && player.hasPermission("rapor.admin")) {
            report = plugin.getReportManager().getReport(targetId);
        } else if (player.hasPermission("rapor.admin")) {
            // Önce admin'ın scoreboard'da izlediği raporu kontrol et (raporcheck'ten
            // tıklanan)
            Integer watchingId = plugin.getReportScoreboard().getWatchingReportId(player.getUniqueId());
            if (watchingId != null) {
                report = plugin.getReportManager().getReport(watchingId);
            }
            // İzlenen rapor yoksa kendi aktif raporunu kontrol et
            if (report == null) {
                report = plugin.getReportManager().getPlayerActiveReport(player.getUniqueId());
            }
        } else {
            report = plugin.getReportManager().getPlayerActiveReport(player.getUniqueId());
        }

        if (report == null || !report.isOpen()) {
            player.sendMessage(plugin.getMessageManager().getMessage("report.no_active"));
            return true;
        }

        if (!confirmed) {
            net.md_5.bungee.api.chat.TextComponent message = new net.md_5.bungee.api.chat.TextComponent(
                    "§e⚠ Raporu kapatmak üzeresiniz. Onaylıyor musunuz? ");

            net.md_5.bungee.api.chat.TextComponent confirmBtn = new net.md_5.bungee.api.chat.TextComponent(
                    "§a§l[ONAYLA]");

            // Reconstruct command: If targetId exists, include it.
            String commandCmd = "/raporkapat " + (targetId != null ? targetId + " " : "") + "--confirm";

            confirmBtn.setClickEvent(new net.md_5.bungee.api.chat.ClickEvent(
                    net.md_5.bungee.api.chat.ClickEvent.Action.RUN_COMMAND,
                    commandCmd));
            confirmBtn.setHoverEvent(new net.md_5.bungee.api.chat.HoverEvent(
                    net.md_5.bungee.api.chat.HoverEvent.Action.SHOW_TEXT,
                    new net.md_5.bungee.api.chat.ComponentBuilder("§aKapatmak için tıkla").create()));

            message.addExtra(confirmBtn);
            player.spigot().sendMessage(message);
            return true;
        }

        // Call Centralized Close Logic
        plugin.getDiscordManager().closeTicket(report, player.getName());

        player.sendMessage(plugin.getMessageManager().getMessage("report.closed_success").replace("{id}",
                String.valueOf(report.getReportId())));
        return true;
    }
}
