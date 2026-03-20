package com.discordlink.commands;

import com.discordlink.core.DiscordLinkPlugin;
import com.discordlink.managers.Report;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.List;

public class ReportCheckCommand implements CommandExecutor {
    private final DiscordLinkPlugin plugin;
    public static final String GUI_TITLE = "§6§lAçık Destek Talepleri";

    public ReportCheckCommand(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player))
            return true;
        Player player = (Player) sender;

        if (!player.hasPermission("rapor.admin"))
            return true;

        if (plugin.getReportManager() == null) {
            player.sendMessage("§c§l[CDiscord] §cRapor sistemi henüz başlatılmadı!");
            return true;
        }

        List<Report> openReports = plugin.getReportManager().getOpenReports();

        if (openReports == null || openReports.isEmpty()) {
            player.sendMessage("§b§l[CDiscord] §eŞu anda açık destek talebi bulunmuyor.");
            return true;
        }

        // Sort reports: oldest first (longest waiting)
        openReports.sort(java.util.Comparator.comparing(Report::getCreatedAt));

        Inventory gui = Bukkit.createInventory(null, 54, "§6§lAçık Destek Talepleri");

        for (Report report : openReports) {
            ItemStack item = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) item.getItemMeta();
            if (meta != null) {
                meta.setOwningPlayer(Bukkit.getOfflinePlayer(report.getPlayerUuid()));

                List<String> lore = new java.util.ArrayList<>();
                if (!report.isLastMessageFromAdmin()) {
                    meta.setDisplayName("§a§l🎫 Rapor #" + report.getReportId() + " (Yeni Mesaj)");
                    lore.add("§7Durum: §aYanıt Bekliyor...");
                } else {
                    meta.setDisplayName("§e§l🎫 Rapor #" + report.getReportId() + " (Cevaplandı)");
                    lore.add("§7Durum: §eOyuncu Yanıtı Bekleniyor");
                }

                lore.add("§7Açan: §f" + report.getPlayerName());
                lore.add("§7Tarih: §f" + report.getCreatedAt().toString());
                meta.setLore(lore);

                // Store report ID in PersistentDataContainer for reliable click handling
                org.bukkit.NamespacedKey key = new org.bukkit.NamespacedKey(plugin, "report_id");
                meta.getPersistentDataContainer().set(key, org.bukkit.persistence.PersistentDataType.INTEGER,
                        report.getReportId());

                item.setItemMeta(meta);
            }
            gui.addItem(item);
        }

        player.openInventory(gui);
        return true;
    }
}
