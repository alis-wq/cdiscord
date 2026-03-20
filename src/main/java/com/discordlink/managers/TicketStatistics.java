package com.discordlink.managers;

import com.discordlink.core.DiscordLinkPlugin;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Admin istatistiklerini tutan ve yöneten sınıf
 * Ticket kapandığında en çok geçerli mesaj atan admin'e ticket kredisi verilir
 */
public class TicketStatistics {
    private final DiscordLinkPlugin plugin;
    private final File statsFile;
    private FileConfiguration statsConfig;

    // Aktif ticket'lardaki admin mesaj sayıları (ticket kapanana kadar)
    // ticketId -> (adminDiscordId -> validMessageCount)
    private final Map<Integer, Map<String, Integer>> ticketAdminMessages = new ConcurrentHashMap<>();

    // Admin Discord ID -> Kazandığı ticket sayıları (timestamp ile)
    private final Map<String, List<Long>> adminTicketCredits = new ConcurrentHashMap<>();

    // Toplam ticket sayısı
    private int totalTickets = 0;

    // Minimum mesaj uzunluğu (random/kısa mesajları filtrelemek için)
    private static final int MIN_MESSAGE_LENGTH = 5;
    // Ardışık aynı karakter oranı eşiği (random mesajları filtrelemek için)
    private static final double MAX_REPEAT_RATIO = 0.6;

    public TicketStatistics(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
        this.statsFile = new File(plugin.getDataFolder(), "statistics.yml");
        loadStats();
    }

    /**
     * Admin bir ticket'a mesaj attığında çağrılır
     * Mesaj geçerli mi kontrol edilir ve sayılır
     */
    public void recordAdminMessage(String adminDiscordId, int ticketId, String messageContent) {
        // Mesaj geçerli mi kontrol et
        if (!isValidMessage(messageContent)) {
            return;
        }

        ticketAdminMessages.computeIfAbsent(ticketId, k -> new ConcurrentHashMap<>())
                .merge(adminDiscordId, 1, Integer::sum);
    }

    /**
     * Mesajın geçerli olup olmadığını kontrol eder
     * - Çok kısa mesajlar geçersiz
     * - Random karakterler içeren mesajlar geçersiz
     * - Ardışık tek harfler geçersiz
     */
    private boolean isValidMessage(String content) {
        if (content == null)
            return false;

        String trimmed = content.trim();

        // Minimum uzunluk kontrolü
        if (trimmed.length() < MIN_MESSAGE_LENGTH) {
            return false;
        }

        // Sadece tek karakterden oluşuyorsa geçersiz (aaaaaaa)
        if (trimmed.chars().distinct().count() == 1) {
            return false;
        }

        // Çok fazla tekrarlayan karakter varsa geçersiz (ASDFASDFASDF)
        if (hasHighRepeatRatio(trimmed)) {
            return false;
        }

        // Sadece büyük harflerden oluşan kısa mesajlar (random gibi)
        if (trimmed.length() < 15 && trimmed.equals(trimmed.toUpperCase()) && !trimmed.matches(".*[a-zğüşıöç].*")) {
            // Eğer anlamlı kelime yoksa
            if (!containsMeaningfulWord(trimmed)) {
                return false;
            }
        }

        return true;
    }

    private boolean hasHighRepeatRatio(String text) {
        if (text.length() < 4)
            return false;

        Map<Character, Integer> charCount = new HashMap<>();
        for (char c : text.toLowerCase().toCharArray()) {
            if (Character.isLetterOrDigit(c)) {
                charCount.merge(c, 1, Integer::sum);
            }
        }

        if (charCount.isEmpty())
            return false;

        int maxCount = charCount.values().stream().max(Integer::compare).orElse(0);
        int totalLetters = charCount.values().stream().mapToInt(Integer::intValue).sum();

        return (double) maxCount / totalLetters > MAX_REPEAT_RATIO;
    }

    private boolean containsMeaningfulWord(String text) {
        // Bazı yaygın Türkçe/İngilizce kelimeler
        String[] meaningfulWords = { "merhaba", "selam", "tamam", "evet", "hayır", "ok", "teşekkür",
                "hello", "hi", "yes", "no", "thanks", "okay", "sorun", "yardım", "help" };

        String lower = text.toLowerCase();
        for (String word : meaningfulWords) {
            if (lower.contains(word)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Ticket kapandığında çağrılır
     * En çok geçerli mesaj atan admin'e kredi verilir
     */
    public void onTicketClosed(int ticketId) {
        Map<String, Integer> adminMessages = ticketAdminMessages.remove(ticketId);

        if (adminMessages == null || adminMessages.isEmpty()) {
            return;
        }

        // En çok mesaj atan admini bul
        String topAdmin = adminMessages.entrySet().stream()
                .max(Comparator.comparingInt(Map.Entry::getValue))
                .map(Map.Entry::getKey)
                .orElse(null);

        if (topAdmin != null) {
            // Bu admin'e ticket kredisi ver
            adminTicketCredits.computeIfAbsent(topAdmin, k -> new ArrayList<>())
                    .add(Instant.now().toEpochMilli());

            plugin.getLogger().info("Ticket #" + ticketId + " kredisi " + topAdmin + " adminına verildi. (" +
                    adminMessages.get(topAdmin) + " mesaj)");

            saveStats();
        }
    }

    /**
     * Oyuncu bir ticket'a mesaj attığında çağrılır (sayılmaz, sadece log)
     */
    public void recordPlayerMessage() {
        // Oyuncu mesajları artık sayılmıyor
    }

    /**
     * Yeni ticket oluşturulduğunda çağrılır
     */
    public void recordNewTicket() {
        totalTickets++;
        saveStats();
    }

    /**
     * Zaman periyodu enum
     */
    public enum TimePeriod {
        DAY(1, "Son 1 Gün"),
        WEEK(7, "Son 1 Hafta"),
        MONTH(30, "Son 1 Ay"),
        ALL(0, "Tüm Zamanlar");

        private final int days;
        private final String displayName;

        TimePeriod(int days, String displayName) {
            this.days = days;
            this.displayName = displayName;
        }

        public int getDays() {
            return days;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    /**
     * Belirli bir zaman periyodunda admin istatistiklerini döndürür
     */
    public Map<String, AdminStats> getAdminStats(TimePeriod period) {
        Map<String, AdminStats> stats = new HashMap<>();
        long cutoff = period == TimePeriod.ALL ? 0
                : Instant.now().minus(period.getDays(), ChronoUnit.DAYS).toEpochMilli();

        for (Map.Entry<String, List<Long>> entry : adminTicketCredits.entrySet()) {
            String adminId = entry.getKey();
            List<Long> timestamps = entry.getValue();

            // Belirtilen zaman aralığındaki kredileri say
            int ticketCount = (int) timestamps.stream()
                    .filter(ts -> ts > cutoff)
                    .count();

            if (ticketCount > 0) {
                stats.put(adminId, new AdminStats(ticketCount, ticketCount)); // uniqueTickets = totalMessages artık
            }
        }

        return stats;
    }

    /**
     * Tüm adminlerin istatistiklerini döndürür (tüm zamanlar)
     */
    public Map<String, AdminStats> getAllAdminStats() {
        return getAdminStats(TimePeriod.ALL);
    }

    /**
     * Belirli periyottaki toplam ticket kredisi
     */
    public int getTotalMessages(TimePeriod period) {
        long cutoff = period == TimePeriod.ALL ? 0
                : Instant.now().minus(period.getDays(), ChronoUnit.DAYS).toEpochMilli();

        return adminTicketCredits.values().stream()
                .flatMap(List::stream)
                .filter(ts -> ts > cutoff)
                .mapToInt(ts -> 1)
                .sum();
    }

    public int getTotalTicketMessages() {
        return getTotalMessages(TimePeriod.ALL);
    }

    public int getTotalTickets() {
        return totalTickets;
    }

    private void loadStats() {
        if (!statsFile.exists()) {
            statsConfig = new YamlConfiguration();
            return;
        }

        statsConfig = YamlConfiguration.loadConfiguration(statsFile);

        // Admin kredilerini yükle
        if (statsConfig.contains("admin_credits")) {
            for (String adminId : statsConfig.getConfigurationSection("admin_credits").getKeys(false)) {
                List<Long> timestamps = statsConfig.getLongList("admin_credits." + adminId);
                adminTicketCredits.put(adminId, new ArrayList<>(timestamps));
            }
        }

        totalTickets = statsConfig.getInt("total_tickets", 0);
    }

    public void saveStats() {
        statsConfig = new YamlConfiguration();

        for (Map.Entry<String, List<Long>> entry : adminTicketCredits.entrySet()) {
            statsConfig.set("admin_credits." + entry.getKey(), entry.getValue());
        }

        statsConfig.set("total_tickets", totalTickets);

        try {
            statsConfig.save(statsFile);
        } catch (IOException e) {
            plugin.getLogger().warning("İstatistikler kaydedilemedi: " + e.getMessage());
        }
    }

    /**
     * Eski kayıtları temizler (90 günden eski)
     */
    public void cleanupOldRecords() {
        long cutoff = Instant.now().minus(90, ChronoUnit.DAYS).toEpochMilli();

        for (List<Long> timestamps : adminTicketCredits.values()) {
            timestamps.removeIf(ts -> ts < cutoff);
        }

        saveStats();
    }

    /**
     * Admin istatistikleri için yardımcı sınıf
     */
    public static class AdminStats {
        private final int uniqueTicketsAnswered;
        private final int totalMessages;

        public AdminStats(int uniqueTicketsAnswered, int totalMessages) {
            this.uniqueTicketsAnswered = uniqueTicketsAnswered;
            this.totalMessages = totalMessages;
        }

        public int getUniqueTicketsAnswered() {
            return uniqueTicketsAnswered;
        }

        public int getTotalMessages() {
            return totalMessages;
        }
    }
}
