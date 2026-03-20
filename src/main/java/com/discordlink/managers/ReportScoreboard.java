package com.discordlink.managers;

import com.discordlink.core.DiscordLinkPlugin;
import fr.mrmicky.fastboard.FastBoard;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.*;

public class ReportScoreboard {
    private final DiscordLinkPlugin plugin;
    private final Map<UUID, FastBoard> playerBoards = new HashMap<>();
    private final Map<UUID, Integer> playerReportId = new HashMap<>();
    private final Set<UUID> hiddenBoards = new HashSet<>();
    // Reverse index: reportId → izleyen UUID'ler (O(1) lookup)
    private final Map<Integer, Set<UUID>> reportWatchers = new HashMap<>();

    public ReportScoreboard(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    public void showScoreboard(Player player, int reportId) {
        showScoreboard(player, reportId, false);
    }

    public void showScoreboard(Player player, int reportId, boolean force) {
        if (player == null || !player.isOnline())
            return;
        if (!force && hiddenBoards.contains(player.getUniqueId()))
            return;
        if (force)
            hiddenBoards.remove(player.getUniqueId());

        Report report = plugin.getReportManager().getReport(reportId);
        if (report == null)
            return;

        FastBoard board = playerBoards.computeIfAbsent(player.getUniqueId(), k -> new FastBoard(player));

        // Eski rapor izleme kaydını kaldır
        UUID uuid = player.getUniqueId();
        Integer oldReportId = playerReportId.get(uuid);
        if (oldReportId != null && oldReportId != reportId) {
            removeWatcher(oldReportId, uuid);
        }

        // Yeni rapor izlemesini kaydet
        playerReportId.put(uuid, reportId);
        addWatcher(reportId, uuid);

        board.updateTitle("§6● §bRapor #" + reportId + " §6●");

        List<String> footers = Arrays.asList("", "§c⏹ §f/raporkapat", "§e✏ §f/rapor <mesaj>");
        List<String> headers = new ArrayList<>();
        headers.add("§6📋 " + report.getPlayerName() + " Şikayeti:");
        headers.addAll(getWrappedLines(report.getInitialMessage(), 30, "§f  "));

        // Eğer şikayet sebebi çok uzunsa kırp (maksimum 4 satır yer kaplasın)
        if (headers.size() > 4) {
            headers = headers.subList(0, 4);
            headers.set(3, headers.get(3) + "...");
        }

        List<String> messageHeader = Arrays.asList("", "§a💬 Mesajlar:");

        int availableLinesForMessages = 15 - footers.size() - headers.size() - messageHeader.size();

        LinkedList<String> messageLines = new LinkedList<>();
        List<String> messages = report.getMessages();

        // En yeni mesajdan en eskiye doğru doldur (Sona her zaman en yeniler sığsın)
        for (int i = messages.size() - 1; i >= 0; i--) {
            List<String> wrapped = getWrappedLines(messages.get(i), 30, "");
            if (messageLines.size() + wrapped.size() > availableLinesForMessages) {
                // Eğer mevcut alan dolduysa ve hiç mesaj alamadıysak bari sığanları sondan
                // alalım
                if (messageLines.isEmpty()) {
                    int canFit = availableLinesForMessages;
                    if (canFit > 0) {
                        int startIndex = Math.max(0, wrapped.size() - canFit);
                        for (int j = wrapped.size() - 1; j >= startIndex; j--) {
                            messageLines.addFirst(wrapped.get(j));
                        }
                    }
                }
                break; // Scoreboard sınırı (15 satır) doldu
            } else {
                for (int j = wrapped.size() - 1; j >= 0; j--) {
                    messageLines.addFirst(wrapped.get(j));
                }
            }
        }

        List<String> finalLines = new ArrayList<>();
        finalLines.addAll(headers);
        if (!messageLines.isEmpty() || !messages.isEmpty()) {
            finalLines.addAll(messageHeader);
            finalLines.addAll(messageLines);
        }
        finalLines.addAll(footers);

        board.updateLines(finalLines);
    }

    public void toggleScoreboard(Player player) {
        UUID uuid = player.getUniqueId();
        Integer reportId = playerReportId.get(uuid);

        if (reportId == null) {
            Report active = plugin.getReportManager().getPlayerActiveReport(uuid);
            if (active != null) {
                hiddenBoards.remove(uuid);
                showScoreboard(player, active.getReportId(), true);
                player.sendMessage(plugin.getMessageManager().getMessage("scoreboard.shown"));
                return;
            }
            player.sendMessage(plugin.getMessageManager().getMessage("report.no_active"));
            return;
        }

        if (hiddenBoards.contains(uuid)) {
            hiddenBoards.remove(uuid);
            showScoreboard(player, reportId, true);
            player.sendMessage(plugin.getMessageManager().getMessage("scoreboard.shown"));
        } else {
            hiddenBoards.add(uuid);
            FastBoard board = playerBoards.remove(uuid);
            if (board != null && !board.isDeleted()) {
                board.delete();
            }
            removeWatcher(reportId, uuid);
            playerReportId.remove(uuid);
            player.sendMessage(plugin.getMessageManager().getMessage("scoreboard.hidden"));

            // Bug 5 Fix: Admin gizle yaptıktan sonra kendi aktif raporu varsa otomatik
            // göster
            Report ownReport = plugin.getReportManager().getPlayerActiveReport(uuid);
            if (ownReport != null && ownReport.isOpen() && ownReport.getReportId() != reportId) {
                hiddenBoards.remove(uuid);
                showScoreboard(player, ownReport.getReportId(), true);
            }
        }
    }

    public void hideScoreboard(Player player) {
        UUID uuid = player.getUniqueId();
        Integer reportId = playerReportId.remove(uuid);
        if (reportId != null) {
            removeWatcher(reportId, uuid);
        }
        FastBoard board = playerBoards.remove(uuid);
        if (board != null && !board.isDeleted())
            board.delete();
    }

    public Integer getWatchingReportId(UUID uuid) {
        return playerReportId.get(uuid);
    }

    /**
     * Belirli bir raporu izleyen TÜM oyuncuların scoreboard'ını günceller.
     * Reverse index sayesinde tüm online oyuncuları döngüye sokmaz,
     * sadece o raporu izleyen oyuncuları doğrudan bulur.
     */
    public void refreshWatchers(int reportId) {
        Set<UUID> watchers = reportWatchers.get(reportId);
        if (watchers == null || watchers.isEmpty())
            return;

        // Kopya üzerinden iterasyon (showScoreboard set'i değiştirebilir)
        for (UUID uuid : new ArrayList<>(watchers)) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                showScoreboard(player, reportId, true); // ZORLA GÖSTER (yeni mesaj vb.)
            }
        }
    }

    public void cleanAdminWatching(int reportId) {
        Set<UUID> watchers = reportWatchers.get(reportId);
        if (watchers == null || watchers.isEmpty())
            return;

        for (UUID uuid : new ArrayList<>(watchers)) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                Report playerReport = plugin.getReportManager().getPlayerActiveReport(uuid);
                if (playerReport == null || playerReport.getReportId() != reportId) {
                    hideScoreboard(player);
                }
            }
        }
    }

    public void handlePlayerQuit(Player player) {
        hideScoreboard(player);
    }

    public void handlePlayerJoin(Player player) {
        Report report = plugin.getReportManager().getPlayerActiveReport(player.getUniqueId());
        if (report != null && report.isOpen()) {
            showScoreboard(player, report.getReportId());
        }
    }

    public void cleanup() {
        for (FastBoard board : playerBoards.values()) {
            if (!board.isDeleted()) {
                board.delete();
            }
        }
        playerBoards.clear();
        playerReportId.clear();
        hiddenBoards.clear();
        reportWatchers.clear();
    }

    public void setPlayerReportId(UUID uuid, int reportId) {
        // Eski izlemeyi temizle
        Integer oldReportId = playerReportId.get(uuid);
        if (oldReportId != null && oldReportId != reportId) {
            removeWatcher(oldReportId, uuid);
        }
        playerReportId.put(uuid, reportId);
        addWatcher(reportId, uuid);
    }

    // --- Reverse index yönetimi ---

    private void addWatcher(int reportId, UUID uuid) {
        reportWatchers.computeIfAbsent(reportId, k -> new HashSet<>()).add(uuid);
    }

    private void removeWatcher(int reportId, UUID uuid) {
        Set<UUID> watchers = reportWatchers.get(reportId);
        if (watchers != null) {
            watchers.remove(uuid);
            if (watchers.isEmpty()) {
                reportWatchers.remove(reportId);
            }
        }
    }

    private List<String> getWrappedLines(String text, int limit, String prefix) {
        List<String> result = new ArrayList<>();
        if (text == null || text.isEmpty())
            return result;
        while (text.length() > limit) {
            int splitPoint = limit;
            int lastSpace = text.lastIndexOf(' ', limit);
            if (lastSpace > limit / 2)
                splitPoint = lastSpace;
            result.add(prefix + text.substring(0, splitPoint).trim());
            text = text.substring(splitPoint).trim();
            if (result.size() >= 10) // Sonsuz döngü güvenliği
                break;
        }
        if (!text.isEmpty())
            result.add(prefix + text);
        return result;
    }
}
