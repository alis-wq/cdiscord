package com.discordlink.listeners;

import com.discordlink.core.DiscordLinkPlugin;
import com.discordlink.commands.ReportCheckCommand;
import com.discordlink.managers.Report;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.NamespacedKey;

/**
 * Oyuncu olaylarını ve GUI tıklamalarını dinler
 * Skript: on join, on quit, ve GUI format click olayları
 */
public class PlayerEventListener implements Listener {

    private final DiscordLinkPlugin plugin;

    public PlayerEventListener(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        // Skript: on join -> scoreboard'ı yeniden başlat
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (plugin.getReportScoreboard() != null) {
                plugin.getReportScoreboard().handlePlayerJoin(event.getPlayer());
            }
        }, 1L);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        // Skript: on quit -> scoreboard task'ı temizle
        if (plugin.getReportScoreboard() != null) {
            plugin.getReportScoreboard().handlePlayerQuit(event.getPlayer());
        }
    }

    /**
     * GUI tıklama olayı - Skript'teki format gui slot ... with ... on click
     * karşılığı
     */
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player))
            return;

        String title = event.getView().getTitle();

        // Rapor GUI'si mi kontrol et
        if (!title.startsWith(ReportCheckCommand.GUI_TITLE))
            return;

        // Tıklamayı iptal et (item almayı engelle)
        event.setCancelled(true);

        Player player = (Player) event.getWhoClicked();

        if (!player.hasPermission("rapor.admin")) {
            return;
        }

        ItemStack clicked = event.getCurrentItem();

        if (clicked == null || clicked.getType() == Material.AIR)
            return;
        if (clicked.getType() == Material.GRAY_STAINED_GLASS_PANE)
            return;

        ItemMeta meta = clicked.getItemMeta();
        if (meta == null)
            return;

        // Oyuncu kafası tıklandı - rapor bilgisi al
        // Check for report ID in PersistentDataContainer FIRST (most reliable)
        org.bukkit.persistence.PersistentDataContainer container = meta.getPersistentDataContainer();
        org.bukkit.NamespacedKey key = new org.bukkit.NamespacedKey(plugin, "report_id");
        int reportId = -1;

        if (container.has(key, org.bukkit.persistence.PersistentDataType.INTEGER)) {
            reportId = container.get(key, org.bukkit.persistence.PersistentDataType.INTEGER);
        } else if (meta.getDisplayName() != null) {
            // Fallback: Parse from display name
            String displayName = meta.getDisplayName();
            if (displayName.contains("Rapor #")) {
                try {
                    String idPart = displayName.substring(displayName.indexOf("#") + 1);
                    // Extract just the numbers before any space or color change
                    String numberOnly = idPart.split(" ")[0].replaceAll("(?i)§[0-9a-fk-or]", "").trim();
                    reportId = Integer.parseInt(numberOnly);
                } catch (NumberFormatException e) {
                    plugin.getLogger().warning("Failed to parse report ID from display name: " + displayName);
                }
            }
        }

        if (reportId != -1) {
            Report report = plugin.getReportManager().getReport(reportId);
            if (report != null && report.isOpen()) {
                // GUI'yi kapat
                player.closeInventory();

                // Scoreboard'ı göster
                plugin.getReportScoreboard().showScoreboard(player, reportId, true);
                plugin.getReportScoreboard().setPlayerReportId(player.getUniqueId(), reportId);

                player.sendMessage("§a§l✓ §aRapor #" + reportId + " takip ediliyor!");
                player.sendMessage("§7Admin mod scoreboard aktif.");
                player.sendMessage("§7Mesaj göndermek için: §e/rapor <mesaj>");
            } else {
                player.sendMessage("§cBu rapor artık mevcut değil veya kapalı!");
            }
        } else {
            // No ID found
            plugin.getLogger().info("No report ID found for clicked item. Display name: "
                    + (meta.hasDisplayName() ? meta.getDisplayName() : "N/A"));
        }
    }
}
