package com.discordlink.velocity;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.PostLoginEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.Player;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Properties;
import java.util.UUID;
import java.util.logging.Logger;

@Plugin(id = "cdiscord-velocity", name = "CDiscord", version = "1.0", url = "https://discord.gg/yourserver", description = "Discord Link System for Velocity", authors = {
        "Cesar" })
public class DiscordLinkVelocity {

    private final ProxyServer server;
    private final Logger logger;
    private final Path dataDirectory;
    private HikariDataSource dataSource;
    private String tablePrefix = "dl_";
    private boolean requireLinkToJoin = false;

    @Inject
    public DiscordLinkVelocity(ProxyServer server, Logger logger, @DataDirectory Path dataDirectory) {
        this.server = server;
        this.logger = logger;
        this.dataDirectory = dataDirectory;
    }

    @Subscribe
    public void onProxyInitialize(ProxyInitializeEvent event) {
        logger.info("CDiscord Velocity başlatılıyor...");

        // Load config
        loadConfig();

        // Connect to database
        connectDatabase();

        logger.info("CDiscord Velocity başarıyla yüklendi!");
    }

    @Subscribe
    public void onProxyShutdown(ProxyShutdownEvent event) {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            logger.info("Veritabanı bağlantısı kapatıldı.");
        }
    }

    @Subscribe
    public void onPlayerLogin(PostLoginEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();

        if (!requireLinkToJoin) {
            return; // Link zorunlu değilse kontrol yapma
        }

        if (dataSource == null) {
            logger.warning("Veritabanı bağlantısı yok, oyuncu kontrolü yapılamadı: " + player.getUsername());
            return;
        }

        // Check if player is linked
        server.getScheduler().buildTask(this, () -> {
            boolean isLinked = isPlayerLinked(uuid);
            if (!isLinked) {
                server.getScheduler().buildTask(this, () -> {
                    player.disconnect(Component.text("Discord hesabınızı bağlamalısınız!")
                            .color(NamedTextColor.RED));
                }).schedule();
            }
        }).schedule();
    }

    private void loadConfig() {
        try {
            if (!Files.exists(dataDirectory)) {
                Files.createDirectories(dataDirectory);
            }

            Path configPath = dataDirectory.resolve("config.properties");
            if (!Files.exists(configPath)) {
                // Create default config
                Properties defaults = new Properties();
                defaults.setProperty("database.host", "localhost");
                defaults.setProperty("database.port", "3306");
                defaults.setProperty("database.database", "cdiscord");
                defaults.setProperty("database.user", "root");
                defaults.setProperty("database.password", "password");
                defaults.setProperty("database.table-prefix", "dl_");
                defaults.setProperty("require-link-to-join", "false");

                try (OutputStream out = Files.newOutputStream(configPath)) {
                    defaults.store(out, "CDiscord Velocity Configuration");
                }
            }

            // Load config
            Properties config = new Properties();
            try (InputStream in = Files.newInputStream(configPath)) {
                config.load(in);
            }

            tablePrefix = config.getProperty("database.table-prefix", "dl_");
            requireLinkToJoin = Boolean.parseBoolean(config.getProperty("require-link-to-join", "false"));

        } catch (IOException e) {
            logger.severe("Config dosyası yüklenemedi: " + e.getMessage());
        }
    }

    private void connectDatabase() {
        try {
            Path configPath = dataDirectory.resolve("config.properties");
            Properties config = new Properties();
            try (InputStream in = Files.newInputStream(configPath)) {
                config.load(in);
            }

            String host = config.getProperty("database.host", "localhost");
            int port = Integer.parseInt(config.getProperty("database.port", "3306"));
            String database = config.getProperty("database.database", "cdiscord");
            String user = config.getProperty("database.user", "root");
            String password = config.getProperty("database.password", "");

            // Explicitly load the MySQL driver
            try {
                Class.forName("com.mysql.cj.jdbc.Driver");
            } catch (ClassNotFoundException e) {
                logger.severe("MySQL JDBC sürücüsü bulunamadı! JAR dosyasını kontrol edin.");
                return;
            }

            HikariConfig hikariConfig = new HikariConfig();
            hikariConfig.setDriverClassName("com.mysql.cj.jdbc.Driver");
            hikariConfig.setJdbcUrl(
                    "jdbc:mysql://" + host + ":" + port + "/" + database
                            + "?useSSL=false&autoReconnect=true&allowPublicKeyRetrieval=true");
            hikariConfig.setUsername(user);
            hikariConfig.setPassword(password);
            hikariConfig.addDataSourceProperty("cachePrepStmts", "true");
            hikariConfig.addDataSourceProperty("prepStmtCacheSize", "250");
            hikariConfig.setMaximumPoolSize(5);

            dataSource = new HikariDataSource(hikariConfig);
            logger.info("Veritabanına başarıyla bağlanıldı!");

        } catch (Exception e) {
            logger.severe("Veritabanına bağlanılamadı: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private boolean isPlayerLinked(UUID uuid) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement stmt = connection.prepareStatement(
                        "SELECT discord_id FROM " + tablePrefix + "users WHERE uuid = ?")) {
            stmt.setString(1, uuid.toString());
            ResultSet rs = stmt.executeQuery();
            return rs.next() && rs.getString("discord_id") != null;
        } catch (SQLException e) {
            logger.severe("Oyuncu bağlantısı kontrol edilemedi: " + e.getMessage());
            return true; // Hata durumunda izin ver
        }
    }

    public ProxyServer getServer() {
        return server;
    }

    public Logger getLogger() {
        return logger;
    }

    public HikariDataSource getDataSource() {
        return dataSource;
    }

    public String getTablePrefix() {
        return tablePrefix;
    }
}
