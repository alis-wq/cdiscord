package com.discordlink.web;

import com.discordlink.core.DiscordLinkPlugin;
import fi.iki.elonen.NanoHTTPD;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.concrete.Category;
import net.dv8tion.jda.api.requests.GatewayIntent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ReportWebServer extends NanoHTTPD {

    private final DiscordLinkPlugin plugin;
    private final String authToken;
    private final java.util.UUID setupPlayerUuid;
    private JDA tempJda; // Setup sırasında geçici bağlantı için

    public ReportWebServer(DiscordLinkPlugin plugin, int port, String authToken, java.util.UUID setupPlayerUuid) {
        super(port);
        this.plugin = plugin;
        this.authToken = authToken;
        this.setupPlayerUuid = setupPlayerUuid;
    }

    @Override
    public Response serve(IHTTPSession session) {
        String uri = session.getUri();
        Method method = session.getMethod();

        if (uri.equals("/") && method == Method.GET) {
            return newFixedLengthResponse(Response.Status.OK, "text/html", WebResources.INDEX_HTML);
        }

        if (uri.startsWith("/api/")) {
            // Auth check for strictly API except auth endpoint
            if (!uri.equals("/api/auth")) {
                String tokenHeader = session.getHeaders().get("authorization");
                if (tokenHeader == null || !tokenHeader.equals(authToken)) {
                    return newFixedLengthResponse(Response.Status.UNAUTHORIZED, "text/plain", "Unauthorized");
                }
            }

            if (uri.equals("/api/auth") && method == Method.POST) {
                return handleAuth(session);
            } else if (uri.equals("/api/connect-bot") && method == Method.POST) {
                return handleConnectBot(session);
            } else if (uri.startsWith("/api/guild-data/") && method == Method.GET) {
                return handleGuildData(session, uri.replace("/api/guild-data/", ""));
            } else if (uri.equals("/api/save") && method == Method.POST) {
                return handleSave(session);
            } else if (uri.equals("/api/save-advanced") && method == Method.POST) {
                return handleSaveAdvanced(session);
            }
        }

        return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Not Found");
    }

    private Response handleAuth(IHTTPSession session) {
        try {
            // NanoHTTPD'de body okumak için Content-Length'e bakıp InputStream'den oku
            String contentLengthStr = session.getHeaders().get("content-length");
            String token = null;

            if (contentLengthStr != null) {
                int contentLength = Integer.parseInt(contentLengthStr);
                byte[] buf = new byte[contentLength];
                session.getInputStream().read(buf, 0, contentLength);
                token = new String(buf).trim();
            }

            // Fallback: parseBody ile dene
            if (token == null || token.isEmpty()) {
                Map<String, String> files = new HashMap<>();
                session.parseBody(files);
                token = files.get("postData");
                if (token != null)
                    token = token.trim();
            }

            // Tırnak işaretlerini kaldır
            if (token != null) {
                if (token.startsWith("\"") && token.endsWith("\"")) {
                    token = token.substring(1, token.length() - 1).trim();
                }
            }

            plugin.getLogger().info("[Setup Auth] Received token: '" + token + "', Expected: '" + authToken + "'");

            if (token != null && token.equals(authToken)) {
                return newFixedLengthResponse(Response.Status.OK, "text/plain", "OK");
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Auth error: " + e.getMessage());
            e.printStackTrace();
        }
        return newFixedLengthResponse(Response.Status.UNAUTHORIZED, "text/plain", "Invalid Token");
    }

    private Response handleConnectBot(IHTTPSession session) {
        try {
            Map<String, String> files = new HashMap<>();
            session.parseBody(files);
            String botToken = files.get("postData");

            if (tempJda != null)
                tempJda.shutdown();

            tempJda = JDABuilder.createDefault(botToken)
                    .enableIntents(GatewayIntent.GUILD_MEMBERS, GatewayIntent.GUILD_MESSAGES)
                    .build();
            tempJda.awaitReady();

            List<Guild> guilds = tempJda.getGuilds();
            StringBuilder json = new StringBuilder("[");
            for (int i = 0; i < guilds.size(); i++) {
                Guild g = guilds.get(i);
                json.append(String.format("{\"id\":\"%s\",\"name\":\"%s\"}", g.getId(), escape(g.getName())));
                if (i < guilds.size() - 1)
                    json.append(",");
            }
            json.append("]");

            return newFixedLengthResponse(Response.Status.OK, "application/json", json.toString());

        } catch (Exception e) {
            e.printStackTrace();
            return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "text/plain",
                    "Failed to connect: " + e.getMessage());
        }
    }

    private Response handleGuildData(IHTTPSession session, String guildId) {
        if (tempJda == null)
            return newFixedLengthResponse(Response.Status.BAD_REQUEST, "text/plain", "Bot not connected");

        if (guildId == null || guildId.isEmpty())
            return newFixedLengthResponse(Response.Status.BAD_REQUEST, "text/plain", "Guild ID is required");

        Guild guild = tempJda.getGuildById(guildId);
        if (guild == null)
            return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Guild not found");

        List<Category> categories = guild.getCategories();
        List<Role> roles = guild.getRoles();
        List<net.dv8tion.jda.api.entities.channel.concrete.TextChannel> channels = guild.getTextChannels();

        StringBuilder json = new StringBuilder("{");

        json.append("\"categories\":[");
        for (int i = 0; i < categories.size(); i++) {
            Category c = categories.get(i);
            json.append(String.format("{\"id\":\"%s\",\"name\":\"%s\"}", c.getId(), escape(c.getName())));
            if (i < categories.size() - 1)
                json.append(",");
        }
        json.append("],");

        json.append("\"roles\":[");
        for (int i = 0; i < roles.size(); i++) {
            Role r = roles.get(i);
            json.append(String.format("{\"id\":\"%s\",\"name\":\"%s\"}", r.getId(), escape(r.getName())));
            if (i < roles.size() - 1)
                json.append(",");
        }
        json.append("],");

        json.append("\"channels\":[");
        for (int i = 0; i < channels.size(); i++) {
            net.dv8tion.jda.api.entities.channel.concrete.TextChannel c = channels.get(i);
            json.append(String.format("{\"id\":\"%s\",\"name\":\"%s\"}", c.getId(), escape(c.getName())));
            if (i < channels.size() - 1)
                json.append(",");
        }
        json.append("]");

        json.append("}");

        return newFixedLengthResponse(Response.Status.OK, "application/json", json.toString());
    }

    private Response handleSave(IHTTPSession session) {
        try {
            Map<String, String> files = new HashMap<>();
            session.parseBody(files);
            String body = files.get("postData");

            String botToken = extractJsonValue(body, "botToken");
            String guildId = extractJsonValue(body, "guildId");
            String categoryId = extractJsonValue(body, "categoryId");
            String archiveCategoryId = extractJsonValue(body, "archiveCategoryId");
            String staffRoleId = extractJsonValue(body, "staffRoleId");
            String language = extractJsonValue(body, "language");
            String logsEnabledStr = extractJsonValue(body, "logsEnabled");
            String logChannelId = extractJsonValue(body, "logChannelId");
            String botActivity = extractJsonValue(body, "botActivity");

            // Save to local config
            plugin.getConfig().set("bot_token", botToken);
            plugin.getConfig().set("guild_id", guildId);
            plugin.getConfig().set("ticket_category_id", categoryId);
            plugin.getConfig().set("closed_ticket_category_id", archiveCategoryId);
            plugin.getConfig().set("support_role_id", staffRoleId);
            plugin.getConfig().set("archive_category_id", archiveCategoryId);

            if (language != null)
                plugin.getConfig().set("language", language);
            if (logsEnabledStr != null)
                plugin.getConfig().set("logs_enabled", logsEnabledStr.equals("true"));
            if (logChannelId != null)
                plugin.getConfig().set("log_channel_id", logChannelId);
            if (botActivity != null)
                plugin.getConfig().set("bot_activity", botActivity);

            plugin.saveConfig();

            // --- SYNC TO DATABASE FOR MULTI-SERVER ---
            if (plugin.getDatabaseManager() != null && plugin.getDatabaseManager().getDataSource() != null) {
                plugin.getDatabaseManager().saveConfigToDb("bot_token", botToken);
                plugin.getDatabaseManager().saveConfigToDb("guild_id", guildId);
                plugin.getDatabaseManager().saveConfigToDb("ticket_category_id", categoryId);
                plugin.getDatabaseManager().saveConfigToDb("closed_ticket_category_id", archiveCategoryId);
                plugin.getDatabaseManager().saveConfigToDb("support_role_id", staffRoleId);
                if (language != null)
                    plugin.getDatabaseManager().saveConfigToDb("language", language);
                if (logsEnabledStr != null)
                    plugin.getDatabaseManager().saveConfigToDb("logs_enabled", logsEnabledStr);
                if (logChannelId != null)
                    plugin.getDatabaseManager().saveConfigToDb("log_channel_id", logChannelId);
                if (botActivity != null)
                    plugin.getDatabaseManager().saveConfigToDb("bot_activity", botActivity);

                plugin.getLogger().info("[CDiscord] Config synced to database for multi-server support.");
            }

            plugin.getMessageManager().reloadMessages();

            // Notify Owner on Discord (using tempJda before shutdown)
            if (tempJda != null && guildId != null && !guildId.isEmpty()) {
                try {
                    Guild guild = tempJda.getGuildById(guildId);
                    if (guild != null) {
                        guild.retrieveOwner().queue(owner -> {
                            owner.getUser().openPrivateChannel().queue(channel -> {
                                String serverName = plugin.getServer().getName();
                                String msg = plugin.getConfig().getString("setup_success_message",
                                        "✅ **Setup Completed!** for **" + serverName + "**");
                                if (msg != null && !msg.isEmpty()) {
                                    channel.sendMessage(msg.replace("{server}", serverName)).queue();
                                }
                            });
                        });
                    }
                } catch (Exception ignored) {
                }
            }

            // Reload Bot
            if (plugin.getDiscordManager() != null) {
                plugin.getDiscordManager().reload();
            }

            // Notify Player
            if (setupPlayerUuid != null) {
                org.bukkit.entity.Player player = plugin.getServer().getPlayer(setupPlayerUuid);
                if (player != null && player.isOnline()) {
                    player.sendMessage(plugin.getMessageManager().getMessage("setup.saved"));
                    player.sendMessage(plugin.getMessageManager().getMessage("setup.reload_success"));
                }
            }

            if (tempJda != null) {
                tempJda.shutdown();
                tempJda = null;
            }

            // Stop setup server after save (delayed to ensure response is sent)
            plugin.getServer().getScheduler().runTaskLater(plugin, plugin::stopSetup, 40L); // 2 seconds

            return newFixedLengthResponse(Response.Status.OK, "text/plain", "Saved");
        } catch (Exception e) {
            e.printStackTrace();
            return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "text/plain", e.getMessage());
        }
    }

    // Helper to safely stringify JSON
    private String escape(String s) {
        if (s == null)
            return "";
        return s.replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }

    // Very basic JSON extractor for flat objects
    private String extractJsonValue(String json, String key) {
        String pattern = "\"" + key + "\":\"";
        int start = json.indexOf(pattern);
        if (start == -1)
            return null;
        start += pattern.length();
        int end = json.indexOf("\"", start);
        if (end == -1)
            return null;
        return json.substring(start, end);
    }

    private Response handleSaveAdvanced(IHTTPSession session) {
        try {
            Map<String, String> files = new HashMap<>();
            session.parseBody(files);
            String body = files.get("postData");

            String section = extractJsonValue(body, "section");
            if (section == null) {
                return newFixedLengthResponse(Response.Status.BAD_REQUEST, "text/plain", "Missing section");
            }

            switch (section) {
                case "oauth2": {
                    String clientId = extractJsonValue(body, "client_id");
                    String clientSecret = extractJsonValue(body, "client_secret");
                    String redirectUri = extractJsonValue(body, "redirect_uri");
                    String scope = extractJsonValue(body, "scope");
                    if (clientId != null && !clientId.isEmpty())
                        plugin.getConfig().set("oauth2.client_id", clientId);
                    if (clientSecret != null && !clientSecret.isEmpty())
                        plugin.getConfig().set("oauth2.client_secret", clientSecret);
                    if (redirectUri != null && !redirectUri.isEmpty())
                        plugin.getConfig().set("oauth2.redirect_uri", redirectUri);
                    if (scope != null && !scope.isEmpty())
                        plugin.getConfig().set("oauth2.scope", scope);
                    break;
                }
                case "transcript": {
                    String enabled = extractJsonValue(body, "enabled");
                    String port = extractJsonValue(body, "port");
                    String baseUrl = extractJsonValue(body, "base_url");
                    String expiry = extractJsonValue(body, "token_expiry_hours");
                    if (enabled != null)
                        plugin.getConfig().set("transcript.enabled", enabled.equals("true"));
                    if (port != null && !port.isEmpty())
                        plugin.getConfig().set("transcript.port", Integer.parseInt(port));
                    if (baseUrl != null && !baseUrl.isEmpty())
                        plugin.getConfig().set("transcript.base_url", baseUrl);
                    if (expiry != null && !expiry.isEmpty())
                        plugin.getConfig().set("transcript.token_expiry_hours", Integer.parseInt(expiry));
                    break;
                }
                case "database": {
                    String enabled = extractJsonValue(body, "enabled");
                    String host = extractJsonValue(body, "host");
                    String port = extractJsonValue(body, "port");
                    String database = extractJsonValue(body, "database");
                    String user = extractJsonValue(body, "user");
                    String password = extractJsonValue(body, "password");
                    String prefix = extractJsonValue(body, "table_prefix");
                    if (enabled != null)
                        plugin.getConfig().set("database.enabled", enabled.equals("true"));
                    if (host != null && !host.isEmpty())
                        plugin.getConfig().set("database.host", host);
                    if (port != null && !port.isEmpty())
                        plugin.getConfig().set("database.port", Integer.parseInt(port));
                    if (database != null && !database.isEmpty())
                        plugin.getConfig().set("database.database", database);
                    if (user != null && !user.isEmpty())
                        plugin.getConfig().set("database.user", user);
                    if (password != null && !password.isEmpty())
                        plugin.getConfig().set("database.password", password);
                    if (prefix != null && !prefix.isEmpty())
                        plugin.getConfig().set("database.table-prefix", prefix);
                    break;
                }
                default:
                    return newFixedLengthResponse(Response.Status.BAD_REQUEST, "text/plain",
                            "Unknown section: " + section);
            }

            plugin.saveConfig();
            plugin.getLogger().info("[CDiscord] Advanced settings saved: " + section);
            return newFixedLengthResponse(Response.Status.OK, "text/plain", "Saved");
        } catch (Exception e) {
            e.printStackTrace();
            return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "text/plain", e.getMessage());
        }
    }

    public void stopServer() {
        if (tempJda != null)
            tempJda.shutdown();
        this.stop();
    }
}
