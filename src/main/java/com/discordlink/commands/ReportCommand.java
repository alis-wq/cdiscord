package com.discordlink.commands;

import com.discordlink.core.DiscordLinkPlugin;
import com.discordlink.managers.Report;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.UUID;

public class ReportCommand implements CommandExecutor {
    private final DiscordLinkPlugin plugin;

    public ReportCommand(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Handle console/admin commands that don't require player sender first
        if (args.length > 0) {
            String sub = args[0].toLowerCase();

            if (sub.equals("create") || sub.equals("olustur")) {
                if (!sender.hasPermission("rapor.admin")) {
                    sender.sendMessage(plugin.getMessageManager().getMessage("general.no_permission"));
                    return true;
                }

                if (args.length < 3) {
                    sender.sendMessage(plugin.getMessageManager().getMessage("general.invalid_usage").replace("{usage}",
                            "/rapor create <player> <message>"));
                    return true;
                }

                String targetName = args[1];
                String message = String.join(" ", Arrays.copyOfRange(args, 2, args.length));

                // Try to find player
                OfflinePlayer target = Bukkit.getOfflinePlayer(targetName);
                if (target == null) { // Should rarely happen as getOfflinePlayer creates a profile
                    sender.sendMessage("§cPlayer not found!");
                    return true;
                }

                if (!target.hasPlayedBefore() && !target.isOnline()) {
                    sender.sendMessage("§cWarning: This player has never played before.");
                }

                Report report = plugin.getReportManager().createReport(target.getUniqueId(), targetName, message);
                sender.sendMessage(plugin.getMessageManager().getMessage("report.created") + " #" + report.getReportId()
                        + " (For: " + targetName + ")");

                if (plugin.getDiscordManager() != null) {
                    plugin.getDiscordManager().createTicketChannel(report, message);
                } else {
                    sender.sendMessage("§cDiscord connection failed!");
                }
                return true;
            }
        }

        if (!(sender instanceof Player)) {
            sender.sendMessage("§cThis command can only be used by players (except 'create' subcommand).");
            return true;
        }
        Player player = (Player) sender;

        if (args.length == 0) {
            player.sendMessage(plugin.getMessageManager().getMessage("general.invalid_usage").replace("{usage}",
                    "/rapor <mesaj>"));
            return true;
        }

        String sub = args[0].toLowerCase();
        switch (sub) {
            case "setup":
                if (player.hasPermission("rapor.admin")) {
                    if (plugin.isConfigured()) {
                        plugin.getSetupListener().openGui(player);
                    } else {
                        plugin.startSetupFlow(player.getUniqueId());
                        plugin.sendSetupMessage(player);
                    }
                } else {
                    player.sendMessage(plugin.getMessageManager().getMessage("general.no_permission"));
                }
                return true;
            case "check":
                if (player.hasPermission("rapor.admin")) {
                    plugin.getServer().dispatchCommand(player, "raporcheck");
                } else {
                    player.sendMessage(plugin.getMessageManager().getMessage("general.no_permission"));
                }
                return true;
            case "kapat":
                plugin.getServer().dispatchCommand(player, "raporkapat");
                return true;
            case "gizle":
                plugin.getServer().dispatchCommand(player, "raporgizle");
                return true;
            case "stats":
            case "istatistik":
                if (player.hasPermission("rapor.admin")) {
                    new StatsCommand(plugin).onCommand(sender, command, label, args);
                } else {
                    player.sendMessage(plugin.getMessageManager().getMessage("general.no_permission"));
                }
                return true;
        }

        Report activeReport = plugin.getReportManager().getPlayerActiveReport(player.getUniqueId());
        if (activeReport != null && activeReport.isOpen()) {
            String message = String.join(" ", args);
            String formattedMessage = "§a" + player.getName() + "§7: §f" + message;
            plugin.getReportManager().addMessage(activeReport.getReportId(), formattedMessage, false);

            // Send to Discord
            String channelId = activeReport.getDiscordChannelId();
            if (channelId != null && plugin.getDiscordManager().getJda() != null) {
                TextChannel channel = plugin.getDiscordManager().getJda().getTextChannelById(channelId);
                if (channel != null) {
                    channel.sendMessage("**" + player.getName() + "**: " + message).queue();
                }
            }

            // Update Scoreboard — tüm izleyiciler için güncelle
            plugin.getReportScoreboard().refreshWatchers(activeReport.getReportId());
            player.sendMessage(plugin.getMessageManager().getMessage("report.message_sent"));
            return true;
        }

        // Admin scoreboard üzerinden rapor izliyorsa, mesajı o rapora ekle
        Integer watchingId = plugin.getReportScoreboard().getWatchingReportId(player.getUniqueId());
        if (watchingId != null && player.hasPermission("rapor.admin")) {
            Report watchingReport = plugin.getReportManager().getReport(watchingId);
            if (watchingReport != null && watchingReport.isOpen()) {
                String message = String.join(" ", args);
                String formattedMessage = "§c[Admin] §a" + player.getName() + "§7: §f" + message;
                plugin.getReportManager().addMessage(watchingReport.getReportId(), formattedMessage, true);

                // Send to Discord
                String channelId = watchingReport.getDiscordChannelId();
                if (channelId != null && plugin.getDiscordManager().getJda() != null) {
                    TextChannel channel = plugin.getDiscordManager().getJda().getTextChannelById(channelId);
                    if (channel != null) {
                        channel.sendMessage("**[Admin] " + player.getName() + "**: " + message).queue();
                    }
                }

                // Geri bildirim - Report sahibine mesaj at ve scoreboard'ını zorla göster
                Player reportOwner = Bukkit.getPlayer(watchingReport.getPlayerUuid());
                if (reportOwner != null && reportOwner.isOnline()
                        && !reportOwner.getUniqueId().equals(player.getUniqueId())) {
                    reportOwner.sendMessage("§a[Destek] §c[Admin] " + player.getName() + "§7: §f" + message);
                    plugin.getReportScoreboard().showScoreboard(reportOwner, watchingReport.getReportId(), true);
                }

                // Update Scoreboard — tüm izleyiciler için güncelle
                plugin.getReportScoreboard().refreshWatchers(watchingReport.getReportId());
                player.sendMessage(plugin.getMessageManager().getMessage("report.message_sent"));
                return true;
            }
        }

        String message = String.join(" ", args);
        Report report = plugin.getReportManager().createReport(player.getUniqueId(), player.getName(), message);

        player.sendMessage(plugin.getMessageManager().getMessage("report.created") + " #" + report.getReportId());

        // HER ZAMAN SCOREBOARD GÖSTER (Discord başarısız olsa bile oyuncu ticketı yerel
        // olarak takip edebilir)
        plugin.getReportScoreboard().showScoreboard(player, report.getReportId(), true);

        if (plugin.getDiscordManager() != null) {
            plugin.getDiscordManager().createTicketChannel(report, message);
        } else {
            player.sendMessage("§cDiscord bağlantısı kurulamadı!");
        }
        return true;
    }

}
