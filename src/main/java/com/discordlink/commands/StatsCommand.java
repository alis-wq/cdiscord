package com.discordlink.commands;

import com.discordlink.core.DiscordLinkPlugin;
import com.discordlink.managers.TicketStatistics;
import com.discordlink.managers.TicketStatistics.TimePeriod;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.Map;

/**
 * İstatistikleri görüntüleme komutu
 * /cdiscord stats [gun|hafta|ay|tumu]
 */
public class StatsCommand implements CommandExecutor {
    private final DiscordLinkPlugin plugin;

    public StatsCommand(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("Bu komut sadece oyuncular tarafından kullanılabilir!");
            return true;
        }

        Player player = (Player) sender;

        if (!player.hasPermission("rapor.admin")) {
            player.sendMessage(plugin.getMessageManager().getMessage("general.no_permission"));
            return true;
        }

        TicketStatistics stats = plugin.getTicketStatistics();
        if (stats == null) {
            player.sendMessage("§cİstatistik sistemi yüklenemedi!");
            return true;
        }

        // Zaman periyodunu belirle
        TimePeriod period = TimePeriod.ALL;
        if (args.length > 1) {
            String periodArg = args[1].toLowerCase();
            switch (periodArg) {
                case "gun":
                case "gün":
                case "day":
                case "1":
                    period = TimePeriod.DAY;
                    break;
                case "hafta":
                case "week":
                case "7":
                    period = TimePeriod.WEEK;
                    break;
                case "ay":
                case "month":
                case "30":
                    period = TimePeriod.MONTH;
                    break;
                case "tumu":
                case "tümü":
                case "all":
                default:
                    period = TimePeriod.ALL;
                    break;
            }
        }

        showStats(player, stats, period);
        return true;
    }

    private void showStats(Player player, TicketStatistics stats, TimePeriod period) {
        player.sendMessage("§b§l═══════ Ticket İstatistikleri ═══════");
        player.sendMessage("§e§l" + period.getDisplayName());
        player.sendMessage("");

        // Genel istatistikler
        player.sendMessage("§e§lGenel İstatistikler:");
        player.sendMessage("§7► Toplam Ticket Sayısı: §f" + stats.getTotalTickets());
        player.sendMessage("§7► Toplam Mesaj Sayısı: §f" + stats.getTotalMessages(period));
        player.sendMessage("");

        // Admin istatistikleri
        Map<String, TicketStatistics.AdminStats> adminStats = stats.getAdminStats(period);

        if (adminStats.isEmpty()) {
            player.sendMessage("§7Bu dönemde admin istatistiği yok.");
        } else {
            // En aktif admini bul
            String topAdminId = adminStats.entrySet().stream()
                    .max(Comparator.comparingInt(e -> e.getValue().getUniqueTicketsAnswered()))
                    .map(Map.Entry::getKey)
                    .orElse(null);

            if (topAdminId != null) {
                String topAdminName = getAdminName(topAdminId);
                TicketStatistics.AdminStats topStats = adminStats.get(topAdminId);
                player.sendMessage("§6§l⭐ En Aktif Admin:");
                player.sendMessage("§a" + topAdminName);
                player.sendMessage("  §7► Kapattığı Ticket: §f" + topStats.getUniqueTicketsAnswered());
                player.sendMessage("");
            }

            // Tüm adminleri listele
            player.sendMessage("§e§lTüm Adminler:");

            // Sırala: en çok ticket'a cevap veren önce
            adminStats.entrySet().stream()
                    .sorted((a, b) -> Integer.compare(b.getValue().getUniqueTicketsAnswered(),
                            a.getValue().getUniqueTicketsAnswered()))
                    .forEach(entry -> {
                        String adminId = entry.getKey();
                        TicketStatistics.AdminStats adminStat = entry.getValue();
                        String adminName = getAdminName(adminId);

                        boolean isTop = adminId.equals(topAdminId);
                        String prefix = isTop ? "§6⭐ " : "§a";

                        player.sendMessage(prefix + adminName + "§7: §f" +
                                adminStat.getUniqueTicketsAnswered() + " ticket");
                    });
        }

        player.sendMessage("");
        player.sendMessage("§7Kullanım: /cdiscord stats [gun|hafta|ay|tumu]");
        player.sendMessage("§b§l════════════════════════════════════");
    }

    // Admin isim cache'i
    private final java.util.Map<String, String> adminNameCache = new java.util.concurrent.ConcurrentHashMap<>();

    private String getAdminName(String adminId) {
        // Cache'te varsa döndür
        if (adminNameCache.containsKey(adminId)) {
            return adminNameCache.get(adminId);
        }

        if (plugin.getDiscordManager().getJda() != null) {
            String guildId = plugin.getConfig().getString("guild_id");
            if (guildId != null) {
                Guild guild = plugin.getDiscordManager().getJda().getGuildById(guildId);
                if (guild != null) {
                    // Önce cache'e bak
                    Member member = guild.getMemberById(adminId);
                    if (member != null) {
                        String name = member.getEffectiveName();
                        adminNameCache.put(adminId, name);
                        return name;
                    }

                    // Cache'te yoksa API'den çek (async, ama ismi cache'le)
                    try {
                        Member fetchedMember = guild.retrieveMemberById(adminId).complete();
                        if (fetchedMember != null) {
                            String name = fetchedMember.getEffectiveName();
                            adminNameCache.put(adminId, name);
                            return name;
                        }
                    } catch (Exception e) {
                        // Üye bulunamadı veya hata
                    }

                    // User olarak dene
                    try {
                        net.dv8tion.jda.api.entities.User user = plugin.getDiscordManager().getJda()
                                .retrieveUserById(adminId).complete();
                        if (user != null) {
                            String name = user.getName();
                            adminNameCache.put(adminId, name);
                            return name;
                        }
                    } catch (Exception e) {
                        // Kullanıcı bulunamadı
                    }
                }
            }
        }
        return adminId; // Fallback to ID
    }
}
