package com.discordlink.utils;

import com.discordlink.core.DiscordLinkPlugin;
import org.bukkit.Bukkit;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utility class for processing placeholders in messages.
 * Supports various server and player-related placeholders.
 */
public class PlaceholderProcessor {

    private final DiscordLinkPlugin plugin;
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{([^}]+)\\}");

    public PlaceholderProcessor(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Process all placeholders in the given text.
     * 
     * @param text The text containing placeholders
     * @return The text with all placeholders replaced
     */
    public String process(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }

        Map<String, String> placeholders = buildPlaceholders();

        Matcher matcher = PLACEHOLDER_PATTERN.matcher(text);
        StringBuffer result = new StringBuffer();

        while (matcher.find()) {
            String placeholder = matcher.group(1).toLowerCase();
            String replacement = placeholders.getOrDefault(placeholder, matcher.group(0));
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);

        return result.toString();
    }

    /**
     * Build a map of all available placeholders and their current values.
     * 
     * @return Map of placeholder names to their values
     */
    private Map<String, String> buildPlaceholders() {
        Map<String, String> placeholders = new HashMap<>();

        // Player count placeholders
        int onlinePlayers = Bukkit.getOnlinePlayers().size();
        int maxPlayers = Bukkit.getMaxPlayers();

        placeholders.put("oyuncusayisi", String.valueOf(onlinePlayers));
        placeholders.put("oyuncu_sayisi", String.valueOf(onlinePlayers));
        placeholders.put("oyuncu", String.valueOf(onlinePlayers));
        placeholders.put("players", String.valueOf(onlinePlayers));
        placeholders.put("online", String.valueOf(onlinePlayers));
        placeholders.put("cevrimici", String.valueOf(onlinePlayers));

        placeholders.put("maxoyuncu", String.valueOf(maxPlayers));
        placeholders.put("max_oyuncu", String.valueOf(maxPlayers));
        placeholders.put("maxplayers", String.valueOf(maxPlayers));

        // Server placeholders
        placeholders.put("sunucu", Bukkit.getServer().getName());
        placeholders.put("server", Bukkit.getServer().getName());
        placeholders.put("motd", Bukkit.getServer().getMotd());
        placeholders.put("version", Bukkit.getServer().getVersion());
        placeholders.put("surum", Bukkit.getServer().getVersion());

        // TPS placeholder (Paper API - may not be available on Spigot)
        try {
            Object server = Bukkit.getServer();
            java.lang.reflect.Method getTPS = server.getClass().getMethod("getTPS");
            double[] tps = (double[]) getTPS.invoke(server);
            placeholders.put("tps", String.format("%.1f", tps[0]));
        } catch (Exception e) {
            placeholders.put("tps", "N/A");
        }

        // World placeholders
        if (!Bukkit.getWorlds().isEmpty()) {
            placeholders.put("dunya", Bukkit.getWorlds().get(0).getName());
            placeholders.put("world", Bukkit.getWorlds().get(0).getName());

            // Time in main world
            long worldTime = Bukkit.getWorlds().get(0).getTime();
            int hours = (int) ((worldTime / 1000 + 6) % 24);
            int minutes = (int) ((worldTime % 1000) * 60 / 1000);
            placeholders.put("zaman", String.format("%02d:%02d", hours, minutes));
            placeholders.put("time", String.format("%02d:%02d", hours, minutes));
        }

        // Link system stats
        if (plugin.getLinkManager() != null) {
            int linkedCount = plugin.getLinkManager().getLinkedPlayerCount();
            placeholders.put("bagli", String.valueOf(linkedCount));
            placeholders.put("linked", String.valueOf(linkedCount));
            placeholders.put("baglioyuncu", String.valueOf(linkedCount));
        }

        // Report system stats
        if (plugin.getReportManager() != null) {
            int openReports = plugin.getReportManager().getOpenReportCount();
            placeholders.put("raporlar", String.valueOf(openReports));
            placeholders.put("rapor", String.valueOf(openReports));
            placeholders.put("reports", String.valueOf(openReports));
        }

        return placeholders;
    }

    /**
     * Get a list of all available placeholder names for documentation.
     * 
     * @return Array of placeholder names
     */
    public static String[] getAvailablePlaceholders() {
        return new String[] {
                "{oyuncusayisi} - Online oyuncu sayisi",
                "{oyuncu_sayisi} - Online oyuncu sayisi",
                "{oyuncu} - Online oyuncu sayisi",
                "{players} - Online player count",
                "{online} - Online player count",
                "{cevrimici} - Online oyuncu sayisi",
                "{maxoyuncu} - Maksimum oyuncu sayisi",
                "{max_oyuncu} - Maksimum oyuncu sayisi",
                "{maxplayers} - Maximum player count",
                "{sunucu} - Sunucu adi",
                "{server} - Server name",
                "{motd} - Sunucu MOTD",
                "{version} - Sunucu versiyonu",
                "{surum} - Sunucu versiyonu",
                "{tps} - Sunucu TPS",
                "{dunya} - Ana dunya adi",
                "{world} - Main world name",
                "{zaman} - Oyun ici zaman",
                "{time} - In-game time",
                "{bagli} - Bagli oyuncu sayisi",
                "{linked} - Linked player count",
                "{baglioyuncu} - Bagli oyuncu sayisi",
                "{raporlar} - Acik rapor sayisi",
                "{rapor} - Acik rapor sayisi",
                "{reports} - Open report count"
        };
    }
}
