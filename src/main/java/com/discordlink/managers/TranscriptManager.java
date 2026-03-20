package com.discordlink.managers;

import com.discordlink.core.DiscordLinkPlugin;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Transcript (Chat Log) oluşturma ve yönetim sınıfı
 */
public class TranscriptManager {
    private final DiscordLinkPlugin plugin;
    private final File transcriptsFile;
    private final Map<String, TranscriptToken> tokens = new ConcurrentHashMap<>();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

    public TranscriptManager(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
        this.transcriptsFile = new File(plugin.getDataFolder(), "transcripts.yml");
        loadTokens();
    }

    /**
     * Bir ticket için transcript token oluşturur
     */
    public String createTranscriptToken(int reportId) {
        String token = generateToken(32);
        long expiryHours = plugin.getConfig().getLong("transcript.token_expiry_hours", 48);
        Instant expiresAt = Instant.now().plusSeconds(expiryHours * 3600);

        tokens.put(token, new TranscriptToken(reportId, expiresAt));
        saveTokens();

        return token;
    }

    /**
     * Token'ı doğrular ve rapor ID'sini döndürür
     */
    public Integer validateToken(String token) {
        TranscriptToken info = tokens.get(token);
        if (info == null) {
            return null;
        }

        if (Instant.now().isAfter(info.expiresAt)) {
            tokens.remove(token);
            saveTokens();
            return null;
        }

        return info.reportId;
    }

    /**
     * Transcript HTML içeriğini oluşturur
     */
    public String generateTranscriptHtml(Report report) {
        StringBuilder html = new StringBuilder();

        DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd MMMM yyyy, HH:mm")
                .withZone(ZoneId.systemDefault())
                .withLocale(new Locale("tr", "TR"));

        html.append("<!DOCTYPE html>\n<html lang=\"tr\">\n<head>\n");
        html.append("<meta charset=\"UTF-8\">\n");
        html.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n");
        html.append("<title>Ticket #").append(report.getReportId()).append(" - Transcript</title>\n");
        html.append("<style>\n");
        html.append(getTranscriptCss());
        html.append("</style>\n</head>\n<body>\n");

        // Header
        html.append("<div class=\"container\">\n");
        html.append("<header class=\"header\">\n");
        html.append("<div class=\"header-content\">\n");
        html.append("<h1>🎫 Ticket #").append(report.getReportId()).append("</h1>\n");
        html.append("<div class=\"ticket-info\">\n");
        html.append("<span class=\"badge\">").append(report.isOpen() ? "🟢 Açık" : "🔴 Kapalı").append("</span>\n");
        html.append("<span class=\"date\">📅 ").append(dateFormatter.format(report.getCreatedAt())).append("</span>\n");
        html.append("<span class=\"player\">👤 ").append(escapeHtml(report.getPlayerName())).append("</span>\n");
        html.append("</div>\n</div>\n</header>\n\n");

        // Messages
        html.append("<div class=\"messages\">\n");

        // İlk mesaj
        html.append(createMessageHtml(
                report.getPlayerName(),
                "https://minotar.net/helm/" + report.getPlayerName() + "/48.png",
                report.getInitialMessage(),
                report.getCreatedAt(),
                false,
                dateFormatter));

        // Ticket mesajları
        List<String> messages = report.getMessages();
        String ticketOwnerName = report.getPlayerName();

        for (String msg : messages) {
            // Format: "§cAuthorName§7: §fMessage"
            String authorName = ticketOwnerName; // Default to ticket owner
            String content = msg;
            boolean isAdmin = false;

            if (msg.startsWith("§c")) {
                int sepIndex = msg.indexOf("§7: §f");
                if (sepIndex > 0) {
                    authorName = msg.substring(2, sepIndex);
                    content = msg.substring(sepIndex + 6);
                    // Admin check - ticket sahibi değilse admin
                    isAdmin = !authorName.equalsIgnoreCase(ticketOwnerName);
                }
            } else if (msg.contains(": ")) {
                // Alternatif format: "AuthorName: Message"
                int colonIdx = msg.indexOf(": ");
                if (colonIdx > 0 && colonIdx < 30) {
                    authorName = msg.substring(0, colonIdx);
                    content = msg.substring(colonIdx + 2);
                    isAdmin = !authorName.equalsIgnoreCase(ticketOwnerName);
                }
            }

            // Unknown kontrolü
            if (authorName == null || authorName.isEmpty() || authorName.equals("Unknown")) {
                authorName = ticketOwnerName;
            }

            String avatarUrl = "https://minotar.net/helm/" + authorName + "/48.png";

            html.append(createMessageHtml(authorName, avatarUrl, content, Instant.now(), isAdmin, dateFormatter));
        }

        html.append("</div>\n"); // messages

        // Footer
        html.append("<footer class=\"footer\">\n");
        html.append("<p>CDiscord Ticket System tarafından oluşturuldu</p>\n");
        html.append("<p>Toplam ").append(messages.size() + 1).append(" mesaj</p>\n");
        html.append("</footer>\n");

        html.append("</div>\n"); // container
        html.append("</body>\n</html>");

        return html.toString();
    }

    private String createMessageHtml(String author, String avatarUrl, String content,
            Instant timestamp, boolean isAdmin, DateTimeFormatter formatter) {
        StringBuilder msg = new StringBuilder();
        msg.append("<div class=\"message").append(isAdmin ? " admin" : "").append("\">\n");
        msg.append("<img src=\"").append(avatarUrl).append("\" class=\"avatar\" alt=\"avatar\">\n");
        msg.append("<div class=\"message-content\">\n");
        msg.append("<div class=\"message-header\">\n");
        msg.append("<span class=\"author").append(isAdmin ? " admin-name" : "").append("\">")
                .append(escapeHtml(author)).append("</span>\n");
        if (isAdmin) {
            msg.append("<span class=\"admin-badge\">ADMIN</span>\n");
        }
        msg.append("<span class=\"timestamp\">").append(formatter.format(timestamp)).append("</span>\n");
        msg.append("</div>\n");

        // İçeriği işle (URL, resim, video)
        String processedContent = processContent(content);
        msg.append("<div class=\"text\">").append(processedContent).append("</div>\n");

        msg.append("</div>\n</div>\n");
        return msg.toString();
    }

    /**
     * İçeriği işleyerek URL, resim ve videoları HTML'e çevirir
     */
    private String processContent(String content) {
        if (content == null || content.isEmpty())
            return "";

        // Önce HTML escape
        String escaped = escapeHtml(content);

        // URL regex
        String urlRegex = "(https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+)";

        // URL'leri bul ve işle
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(urlRegex);
        java.util.regex.Matcher matcher = pattern.matcher(escaped);

        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String url = matcher.group(1);
            String replacement;

            // Resim mi?
            if (url.matches(".*\\.(png|jpg|jpeg|gif|webp)(\\?.*)?$")) {
                replacement = "<a href=\"" + url + "\" target=\"_blank\"><img src=\"" + url
                        + "\" class=\"media-image\" alt=\"image\"></a>";
            }
            // Video mu?
            else if (url.matches(".*\\.(mp4|webm|mov)(\\?.*)?$")) {
                replacement = "<video src=\"" + url + "\" class=\"media-video\" controls></video>";
            }
            // YouTube?
            else if (url.contains("youtube.com/watch") || url.contains("youtu.be/")) {
                String videoId = extractYoutubeId(url);
                if (videoId != null) {
                    replacement = "<iframe class=\"youtube-embed\" src=\"https://www.youtube.com/embed/" + videoId
                            + "\" frameborder=\"0\" allowfullscreen></iframe>";
                } else {
                    replacement = "<a href=\"" + url + "\" target=\"_blank\" class=\"link\">" + url + "</a>";
                }
            }
            // Normal link
            else {
                replacement = "<a href=\"" + url + "\" target=\"_blank\" class=\"link\">" + url + "</a>";
            }

            matcher.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);

        return sb.toString();
    }

    private String extractYoutubeId(String url) {
        // youtube.com/watch?v=VIDEO_ID veya youtu.be/VIDEO_ID
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
                "(?:youtube\\.com/watch\\?v=|youtu\\.be/)([a-zA-Z0-9_-]{11})");
        java.util.regex.Matcher matcher = pattern.matcher(url);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }

    private String getTranscriptCss() {
        return """
                * { margin: 0; padding: 0; box-sizing: border-box; }
                body {
                    font-family: 'Segoe UI', system-ui, sans-serif;
                    background: linear-gradient(135deg, #1a1a2e 0%, #16213e 50%, #0f3460 100%);
                    min-height: 100vh;
                    color: #e4e4e7;
                }
                .container {
                    max-width: 900px;
                    margin: 0 auto;
                    padding: 20px;
                }
                .header {
                    background: rgba(255,255,255,0.05);
                    backdrop-filter: blur(10px);
                    border-radius: 16px;
                    padding: 24px;
                    margin-bottom: 24px;
                    border: 1px solid rgba(255,255,255,0.1);
                }
                .header h1 {
                    font-size: 1.8rem;
                    margin-bottom: 12px;
                    background: linear-gradient(90deg, #00d4ff, #7c3aed);
                    -webkit-background-clip: text;
                    -webkit-text-fill-color: transparent;
                }
                .ticket-info {
                    display: flex;
                    gap: 16px;
                    flex-wrap: wrap;
                }
                .badge {
                    background: rgba(34, 197, 94, 0.2);
                    color: #22c55e;
                    padding: 4px 12px;
                    border-radius: 20px;
                    font-size: 0.85rem;
                    font-weight: 500;
                }
                .date, .player {
                    color: #a1a1aa;
                    font-size: 0.9rem;
                }
                .messages {
                    display: flex;
                    flex-direction: column;
                    gap: 12px;
                }
                .message {
                    display: flex;
                    gap: 12px;
                    background: rgba(255,255,255,0.03);
                    padding: 16px;
                    border-radius: 12px;
                    border: 1px solid rgba(255,255,255,0.05);
                    transition: background 0.2s;
                }
                .message:hover {
                    background: rgba(255,255,255,0.06);
                }
                .message.admin {
                    background: rgba(124, 58, 237, 0.1);
                    border-left: 3px solid #7c3aed;
                }
                .avatar {
                    width: 48px;
                    height: 48px;
                    border-radius: 50%;
                    flex-shrink: 0;
                }
                .message-content {
                    flex: 1;
                    min-width: 0;
                }
                .message-header {
                    display: flex;
                    align-items: center;
                    gap: 8px;
                    margin-bottom: 4px;
                }
                .author {
                    font-weight: 600;
                    color: #fafafa;
                }
                .admin-name {
                    color: #a78bfa;
                }
                .admin-badge {
                    background: #7c3aed;
                    color: white;
                    padding: 2px 8px;
                    border-radius: 4px;
                    font-size: 0.7rem;
                    font-weight: 700;
                }
                .timestamp {
                    color: #71717a;
                    font-size: 0.8rem;
                    margin-left: auto;
                }
                .text {
                    color: #d4d4d8;
                    line-height: 1.5;
                    word-wrap: break-word;
                }
                .text .link {
                    color: #60a5fa;
                    text-decoration: none;
                }
                .text .link:hover {
                    text-decoration: underline;
                }
                .media-image {
                    max-width: 100%;
                    max-height: 300px;
                    border-radius: 8px;
                    margin-top: 8px;
                    cursor: pointer;
                }
                .media-video {
                    max-width: 100%;
                    max-height: 300px;
                    border-radius: 8px;
                    margin-top: 8px;
                }
                .youtube-embed {
                    width: 100%;
                    max-width: 560px;
                    height: 315px;
                    border-radius: 8px;
                    margin-top: 8px;
                }
                .mention {
                    background: rgba(88, 101, 242, 0.3);
                    color: #7289da;
                    padding: 0 4px;
                    border-radius: 3px;
                    font-weight: 500;
                }
                .footer {
                    margin-top: 24px;
                    text-align: center;
                    color: #71717a;
                    font-size: 0.85rem;
                }
                .footer p {
                    margin: 4px 0;
                }
                @media (max-width: 600px) {
                    .container { padding: 12px; }
                    .header h1 { font-size: 1.4rem; }
                    .message { padding: 12px; }
                    .avatar { width: 40px; height: 40px; }
                    .youtube-embed { height: 200px; }
                }
                """;
    }

    private String escapeHtml(String text) {
        if (text == null)
            return "";
        return text
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String generateToken(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(CHARS.charAt(RANDOM.nextInt(CHARS.length())));
        }
        return sb.toString();
    }

    public String getTranscriptUrl(String token) {
        String baseUrl = plugin.getConfig().getString("transcript.base_url", "http://ageofmc.com:8082");

        // Localhost yerine sunucu IP'sini kullan (VDS/Dedicated için)
        if (baseUrl.contains("localhost")) {
            baseUrl = baseUrl.replace("localhost", plugin.getServerIp());
        }

        return baseUrl + "/transcript/" + token;
    }

    private void loadTokens() {
        if (!transcriptsFile.exists())
            return;

        FileConfiguration config = YamlConfiguration.loadConfiguration(transcriptsFile);
        if (!config.contains("tokens"))
            return;

        for (String token : config.getConfigurationSection("tokens").getKeys(false)) {
            int reportId = config.getInt("tokens." + token + ".report_id");
            long expiryMillis = config.getLong("tokens." + token + ".expires_at");
            tokens.put(token, new TranscriptToken(reportId, Instant.ofEpochMilli(expiryMillis)));
        }
    }

    public void saveTokens() {
        FileConfiguration config = new YamlConfiguration();

        for (Map.Entry<String, TranscriptToken> entry : tokens.entrySet()) {
            String path = "tokens." + entry.getKey();
            config.set(path + ".report_id", entry.getValue().reportId);
            config.set(path + ".expires_at", entry.getValue().expiresAt.toEpochMilli());
        }

        try {
            config.save(transcriptsFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Transcript token'ları kaydedilemedi: " + e.getMessage());
        }
    }

    /**
     * Süresi dolmuş token'ları temizler
     */
    public void cleanupExpiredTokens() {
        Instant now = Instant.now();
        tokens.entrySet().removeIf(e -> now.isAfter(e.getValue().expiresAt));
        saveTokens();
    }

    private static class TranscriptToken {
        final int reportId;
        final Instant expiresAt;

        TranscriptToken(int reportId, Instant expiresAt) {
            this.reportId = reportId;
            this.expiresAt = expiresAt;
        }
    }
}
