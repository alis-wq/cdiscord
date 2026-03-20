package com.discordlink.core;

import com.discordlink.commands.*;
import com.discordlink.database.DatabaseManager;
import com.discordlink.discord.DiscordManager;
import com.discordlink.web.ReportWebServer;
import com.discordlink.listeners.PlayerEventListener;
import com.discordlink.listeners.SetupListener;
import com.discordlink.managers.LinkManager;
import com.discordlink.utils.MessageManager;
import com.discordlink.managers.ReportManager;
import com.discordlink.managers.ConfigManager;
import com.discordlink.managers.ReportScoreboard;
import com.discordlink.managers.TicketStatistics;
import com.discordlink.managers.TranscriptManager;
import com.discordlink.web.TranscriptWebServer;
import org.bukkit.plugin.java.JavaPlugin;

public class DiscordLinkPlugin extends JavaPlugin {

    private DatabaseManager databaseManager;
    private LinkManager linkManager;
    private DiscordManager discordManager;
    private ReportManager reportManager;
    private ReportScoreboard reportScoreboard;
    private MessageManager messageManager;
    private ReportWebServer webServer;
    private com.discordlink.web.LinkWebServer linkWebServer;
    private ConfigManager configManager;
    private SetupListener setupListener;
    private TicketStatistics ticketStatistics;
    private TranscriptManager transcriptManager;
    private TranscriptWebServer transcriptWebServer;
    private com.discordlink.managers.BatchedLogger batchedLogger;
    private String setupToken;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        // Managers
        this.configManager = new com.discordlink.managers.ConfigManager(this);
        this.databaseManager = new DatabaseManager(this);
        this.databaseManager.connect();

        // MULTI-SERVER SYNC: Load config from database if available
        loadConfigFromDatabase();

        this.messageManager = new MessageManager(this);
        this.linkManager = new LinkManager(this);
        this.reportManager = new ReportManager(this);
        this.reportScoreboard = new ReportScoreboard(this);
        this.ticketStatistics = new TicketStatistics(this);
        this.batchedLogger = new com.discordlink.managers.BatchedLogger(this);
        this.transcriptManager = new TranscriptManager(this);
        this.discordManager = new DiscordManager(this);

        // Transcript Web Server
        if (getConfig().getBoolean("transcript.enabled", true)) {
            int transcriptPort = getConfig().getInt("transcript.port", 8082);
            try {
                this.transcriptWebServer = new TranscriptWebServer(this, transcriptPort);
            } catch (Exception e) {
                getLogger().warning("Transcript web sunucusu başlatılamadı: " + e.getMessage());
            }
        }

        // Setup GUI Listener
        this.setupListener = new SetupListener(this);
        getServer().getPluginManager().registerEvents(setupListener, this);

        // Start Discord or Setup
        if (isConfigured()) {
            new Thread(() -> discordManager.start()).start();
            startLinkServer();
        } else {
            startSetupFlow(null);
        }

        // Link Commands
        registerCommand("linkcode", new LinkCodeCommand(this));
        registerCommand("unlink", new UnlinkCommand(this));
        registerCommand("linkstatus", new LinkStatusCommand(this));

        AdminCommand adminCmd = new AdminCommand(this);
        registerCommand("unlinkplayer", adminCmd);
        registerCommand("listlinks", adminCmd);
        registerCommand("clearcode", adminCmd);
        registerCommand("activecodes", adminCmd);
        registerCommand("link", new LinkCommand(this));

        // Consolidated Report & Setup Command
        ReportCommand reportCmd = new ReportCommand(this);
        registerCommand("rapor", reportCmd);

        // Helper Commands (can still be used directly or via /rapor subcommands)
        registerCommand("raporkapat", new com.discordlink.commands.ReportCloseCommand(this));
        registerCommand("raporcheck", new com.discordlink.commands.ReportCheckCommand(this));
        registerCommand("raporgizle", new com.discordlink.commands.ReportToggleCommand(this));
        registerCommand("cdiscordreload", new ReloadCommand(this));
        registerCommand("discorddm", new DiscordDmCommand(this));
        registerCommand("discordmsg", new DiscordMsgCommand(this));
        registerCommand("raporbildirim", new TicketNotifyCommand(this));
        registerCommand("autothread", new AutoChannelCommand(this, "auto_thread_channels", "Auto-Thread"));
        registerCommand("autoreaction", new AutoChannelCommand(this, "auto_reaction_channels", "Auto-Reaction"));

        // Event Listeners
        getServer().getPluginManager().registerEvents(new PlayerEventListener(this), this);
        getServer().getPluginManager().registerEvents(new com.discordlink.listeners.LogListener(this), this);

        // Tasks
        getServer().getScheduler().runTaskTimerAsynchronously(this, () -> {
            linkManager.cleanupExpiredCodes();
        }, 12000L, 12000L);

        // MULTI-SERVER: Periodic config sync check (every 30 seconds)
        getServer().getScheduler().runTaskTimerAsynchronously(this, () -> {
            checkAndSyncConfigFromDatabase();
        }, 600L, 600L); // 600 ticks = 30 seconds

        // MULTI-SERVER: Periodic links sync (every 60 seconds)
        getServer().getScheduler().runTaskTimerAsynchronously(this, () -> {
            if (databaseManager != null && databaseManager.getDataSource() != null) {
                linkManager.loadLinkedAccounts();
            }
        }, 1200L, 1200L); // 1200 ticks = 60 seconds

        // MULTI-SERVER: High-frequency report sync (every 1 second)
        getServer().getScheduler().runTaskTimerAsynchronously(this, () -> {
            if (databaseManager != null && databaseManager.getDataSource() != null) {
                reportManager.syncReportsFromDb();
            }
        }, 20L, 20L); // 20 ticks = 1 second

        getLogger().info("CDiscord başarıyla etkinleştirildi!");

        if (org.bukkit.Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new com.discordlink.hooks.DiscordLinkExpansion(this).register();
        }

        // bStats Metrics
        new org.bstats.bukkit.Metrics(this, 12345);

        // Notify OPs about setup if active
        getServer().getPluginManager().registerEvents(new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler
            public void onJoin(org.bukkit.event.player.PlayerJoinEvent event) {
                if (setupToken != null && event.getPlayer().isOp()) {
                    sendSetupMessage(event.getPlayer());
                }
            }
        }, this);
    }

    public void startSetupFlow(java.util.UUID playerUuid) {
        if (this.setupToken == null) {
            this.setupToken = generateRandomToken(8);
        }
        int port = getConfig().getInt("setup_port", 8080);

        // Eski server varsa kapat
        if (this.webServer != null) {
            try {
                webServer.stopServer();
            } catch (Exception ignored) {
            }
            this.webServer = null;
        }
        // Link server da aynı portu kullanıyor, onu da kapat
        if (this.linkWebServer != null) {
            try {
                linkWebServer.stop();
            } catch (Exception ignored) {
            }
            this.linkWebServer = null;
        }

        this.webServer = new ReportWebServer(this, port, setupToken, playerUuid);
        try {
            webServer.start();
            getLogger().info("===============================================");
            getLogger().info("   CDISCORD SETUP REQUIRED");
            getLogger().info("   URL: http://" + getServerIp() + ":" + port + "/");
            getLogger().info("   TOKEN: " + setupToken);
            getLogger().info("===============================================");
        } catch (Exception e) {
            getLogger().severe("Could not start setup web server: " + e.getMessage());
        }
    }

    private String generateRandomToken(int length) {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        java.util.Random rnd = new java.util.Random();
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(chars.charAt(rnd.nextInt(chars.length())));
        }
        return sb.toString();
    }

    public String getServerIp() {
        String ip = getConfig().getString("server_ip", "auto");

        // If auto or not set, try to detect
        if (ip == null || ip.equalsIgnoreCase("auto")) {
            ip = getServer().getIp();
            if (ip == null || ip.isEmpty() || ip.equals("0.0.0.0")) {
                try {
                    // Try to get actual machine IP via network interface
                    java.util.Enumeration<java.net.NetworkInterface> interfaces = java.net.NetworkInterface
                            .getNetworkInterfaces();
                    while (interfaces != null && interfaces.hasMoreElements()) {
                        java.net.NetworkInterface iface = interfaces.nextElement();
                        if (iface.isLoopback() || !iface.isUp())
                            continue;
                        java.util.Enumeration<java.net.InetAddress> addresses = iface.getInetAddresses();
                        while (addresses.hasMoreElements()) {
                            java.net.InetAddress addr = addresses.nextElement();
                            if (addr instanceof java.net.Inet4Address && !addr.isLoopbackAddress()) {
                                ip = addr.getHostAddress();
                                return ip;
                            }
                        }
                    }
                    // Fallback to getLocalHost
                    ip = java.net.InetAddress.getLocalHost().getHostAddress();
                } catch (Exception e) {
                    ip = "localhost";
                }
            }
        }
        return ip;
    }

    public void sendSetupMessage(org.bukkit.entity.Player player) {
        String ip = getServerIp();
        int port = getConfig().getInt("setup_port", 8080);

        player.sendMessage("§b§l[CDiscord] §eLütfen web tabanlı kurulumu tamamlayın!");
        player.sendMessage("§7Aşağıdaki bağlantıyı açın ve sohbetteki şifreyi girin:");
        player.sendMessage("§bURL: §f§nhttp://" + ip + ":" + port + "/");
        player.sendMessage("§bGiriş Şifresi: §e" + setupToken);
        player.sendMessage("§7§o(Şifreyi web sitesindeki kutucuğa girmelisiniz)");
    }

    @Override
    public void onDisable() {
        if (reportScoreboard != null) {
            reportScoreboard.cleanup();
        }

        if (discordManager != null) {
            discordManager.shutdown();
        }
        if (webServer != null) {
            webServer.stopServer();
        }
        if (linkManager != null) {
            linkManager.saveData();
        }
        if (reportManager != null) {
            reportManager.saveReports();
        }
        if (ticketStatistics != null) {
            ticketStatistics.saveStats();
        }
        if (transcriptManager != null) {
            transcriptManager.saveTokens();
        }
        if (transcriptWebServer != null) {
            transcriptWebServer.stopServer();
        }
        if (linkWebServer != null) {
            linkWebServer.stop(); // NanoHTTPD stop() method
        }
        if (databaseManager != null) {
            databaseManager.disconnect();
        }
        getLogger().info("CDiscord devre dışı bırakıldı!");
    }

    public MessageManager getMessageManager() {
        return messageManager;
    }

    public com.discordlink.managers.ConfigManager getConfigManager() {
        return configManager;
    }

    public LinkManager getLinkManager() {
        return linkManager;
    }

    public DiscordManager getDiscordManager() {
        return discordManager;
    }

    public ReportManager getReportManager() {
        return reportManager;
    }

    public ReportScoreboard getReportScoreboard() {
        return reportScoreboard;
    }

    public com.discordlink.managers.BatchedLogger getBatchedLogger() {
        return batchedLogger;
    }

    public TicketStatistics getTicketStatistics() {
        return ticketStatistics;
    }

    public TranscriptManager getTranscriptManager() {
        return transcriptManager;
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    public boolean isConfigured() {
        String token = getConfig().getString("bot_token");
        String guildId = getConfig().getString("guild_id");
        return token != null && !token.equals("BOT_TOKEN_HERE") && !token.isEmpty() &&
                guildId != null && !guildId.equals("GUILD_ID_HERE") && !guildId.isEmpty();
    }

    public ReportWebServer getWebServer() {
        return webServer;
    }

    public void setWebServer(ReportWebServer webServer) {
        this.webServer = webServer;
    }

    public SetupListener getSetupListener() {
        return setupListener;
    }

    public void stopSetup() {
        if (webServer != null) {
            webServer.stopServer();
            webServer = null;
        }
        this.setupToken = null;
        if (isConfigured()) {
            startLinkServer();
        }
    }

    public void startLinkServer() {
        // Eski link server varsa kapat
        if (this.linkWebServer != null) {
            try {
                linkWebServer.stop();
            } catch (Exception ignored) {
            }
            this.linkWebServer = null;
        }
        // Setup server da aynı portu kullanıyor, onu da kapat
        if (this.webServer != null) {
            try {
                webServer.stopServer();
            } catch (Exception ignored) {
            }
            this.webServer = null;
        }

        int port = getConfig().getInt("setup_port", 8080);
        this.linkWebServer = new com.discordlink.web.LinkWebServer(this, port);
        try {
            this.linkWebServer.start();
            getLogger().info("Link Web Server started on port " + port);
        } catch (Exception e) {
            getLogger().severe("Could not start Link Web Server: " + e.getMessage());
        }
    }

    public void startTranscriptServer() {
        if (this.transcriptWebServer != null) {
            try {
                this.transcriptWebServer.stop();
            } catch (Exception ignored) {
            }
            this.transcriptWebServer = null;
        }

        if (getConfig().getBoolean("transcript.enabled", true)) {
            int transcriptPort = getConfig().getInt("transcript.port", 8082);
            try {
                this.transcriptWebServer = new TranscriptWebServer(this, transcriptPort);
            } catch (Exception e) {
                getLogger().warning("Transcript web sunucusu başlatılamadı: " + e.getMessage());
            }
        }
    }

    private void registerCommand(String name, org.bukkit.command.CommandExecutor executor) {
        org.bukkit.command.PluginCommand command = getCommand(name);
        if (command != null) {
            command.setExecutor(executor);
            if (executor instanceof org.bukkit.command.TabCompleter) {
                command.setTabCompleter((org.bukkit.command.TabCompleter) executor);
            }
        } else {
            getLogger().warning("Komut '" + name + "' plugin.yml içerisinde bulunamadı!");
        }
    }

    /**
     * Loads configuration from the database for multi-server synchronization.
     * If config is found in the database (from another server's setup),
     * it will be applied to this server's local config.
     */
    private void loadConfigFromDatabase() {
        if (databaseManager == null || databaseManager.getDataSource() == null) {
            return;
        }

        try {
            java.util.Map<String, String> dbConfig = databaseManager.getAllConfigFromDb();

            if (dbConfig.isEmpty()) {
                getLogger().info("[MultiServer] No shared config found in database.");
                return;
            }

            String dbToken = dbConfig.get("bot_token");

            // If database has valid config, ALWAYS use it (overwrite local)
            if (dbToken != null && !dbToken.isEmpty() && !dbToken.equals("BOT_TOKEN_HERE")) {
                getLogger().info("[MultiServer] Loading shared config from database...");

                // Apply database config to local config
                for (java.util.Map.Entry<String, String> entry : dbConfig.entrySet()) {
                    String key = entry.getKey();
                    String value = entry.getValue();

                    if (value != null && !value.isEmpty()) {
                        // Bug 2 Fix: support_roles DB'de virgülle ayrılmış string olarak saklanıyor,
                        // ama config'de List<String> olması gerekiyor
                        if (key.equals("support_roles") && value.contains(",")) {
                            java.util.List<String> roleList = java.util.Arrays.asList(value.split("\\s*,\\s*"));
                            getConfig().set(key, roleList);
                        } else {
                            getConfig().set(key, value);
                        }
                    }
                }

                saveConfig();
                reloadConfig();
                getLogger().info("[MultiServer] Config synchronized from database successfully!");
            } else {
                getLogger().info("[MultiServer] Database config not ready, using local config.");
            }

        } catch (Exception e) {
            getLogger().warning("[MultiServer] Failed to load config from database: " + e.getMessage());
        }
    }

    /**
     * Periodically checks the database for config changes and syncs them.
     * This enables real-time config sync without server restart.
     */
    private void checkAndSyncConfigFromDatabase() {
        if (databaseManager == null || databaseManager.getDataSource() == null) {
            return;
        }

        try {
            java.util.Map<String, String> dbConfig = databaseManager.getAllConfigFromDb();

            if (dbConfig.isEmpty()) {
                return; // No config in database yet
            }

            String dbToken = dbConfig.get("bot_token");
            String localToken = getConfig().getString("bot_token", "BOT_TOKEN_HERE");

            // Check if database has valid config but local doesn't
            if (dbToken != null && !dbToken.isEmpty() && !dbToken.equals("BOT_TOKEN_HERE")) {

                // Case 1: Local not configured, database has config
                if (localToken.equals("BOT_TOKEN_HERE") || localToken.isEmpty()) {
                    getLogger().info("[MultiServer] New config found in database! Syncing...");
                    applyDatabaseConfig(dbConfig);
                }
                // Case 2: Check if database config is different (updated from another server)
                else if (!dbToken.equals(localToken)) {
                    getLogger().info("[MultiServer] Config updated from another server! Syncing...");
                    applyDatabaseConfig(dbConfig);
                }
            }

        } catch (Exception e) {
            // Silent fail - don't spam logs
        }
    }

    /**
     * Applies config from database and restarts Discord bot if needed.
     */
    private void applyDatabaseConfig(java.util.Map<String, String> dbConfig) {
        boolean wasConfigured = isConfigured();

        // Apply all config values
        for (java.util.Map.Entry<String, String> entry : dbConfig.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            if (value != null && !value.isEmpty()) {
                // Bug 2 Fix: support_roles'u list olarak set et
                if (key.equals("support_roles") && value.contains(",")) {
                    java.util.List<String> roleList = java.util.Arrays.asList(value.split("\\s*,\\s*"));
                    getConfig().set(key, roleList);
                } else {
                    getConfig().set(key, value);
                }
            }
        }

        saveConfig();
        reloadConfig();
        getLogger().info("[MultiServer] Config synchronized from database!");

        // Stop setup web server if running
        if (webServer != null) {
            stopSetup();
        }

        // Start Discord bot if not running and now configured
        if (!wasConfigured && isConfigured()) {
            getLogger().info("[MultiServer] Starting Discord bot with synced config...");
            getServer().getScheduler().runTask(this, () -> {
                discordManager.start();
                startLinkServer();
            });
        }
        // Restart Discord bot if already running but config changed
        else if (wasConfigured && isConfigured() && discordManager != null) {
            getLogger().info("[MultiServer] Reloading Discord bot with new config...");
            getServer().getScheduler().runTask(this, () -> {
                discordManager.reload();
            });
        }
    }
}
