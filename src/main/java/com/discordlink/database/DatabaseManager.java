package com.discordlink.database;

import com.discordlink.core.DiscordLinkPlugin;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.PreparedStatement;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DatabaseManager {

    private final DiscordLinkPlugin plugin;
    private HikariDataSource dataSource;
    private String tablePrefix;
    private final ExecutorService dbExecutor = Executors.newFixedThreadPool(2);

    public DatabaseManager(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    public void connect() {
        if (!plugin.getConfigManager().getConfig().getBoolean("database.enabled")) {
            plugin.getLogger().info("Database support is disabled in config.");
            return;
        }

        String host = plugin.getConfigManager().getConfig().getString("database.host");
        int port = plugin.getConfigManager().getConfig().getInt("database.port");
        String database = plugin.getConfigManager().getConfig().getString("database.database");
        String user = plugin.getConfigManager().getConfig().getString("database.user");
        String password = plugin.getConfigManager().getConfig().getString("database.password");
        tablePrefix = plugin.getConfigManager().getConfig().getString("database.table-prefix", "dl_");

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + database + "?useSSL=false&autoReconnect=true");
        config.setUsername(user);
        config.setPassword(password);
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");

        try {
            dataSource = new HikariDataSource(config);
            plugin.getLogger().info("Successfully connected to the database!");
            createTables();
        } catch (Exception e) {
            plugin.getLogger().severe("Could not connect to the database! Error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void createTables() {
        try (Connection connection = getConnection()) {
            String usersTable = "CREATE TABLE IF NOT EXISTS " + tablePrefix + "users (" +
                    "uuid VARCHAR(36) PRIMARY KEY, " +
                    "discord_id VARCHAR(20), " +
                    "discord_username VARCHAR(100), " +
                    "linked_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP" +
                    ");";
            try (PreparedStatement statement = connection.prepareStatement(usersTable)) {
                statement.executeUpdate();
            }

            // Reports table for cross-server reports
            String reportsTable = "CREATE TABLE IF NOT EXISTS " + tablePrefix + "reports (" +
                    "id INT PRIMARY KEY, " +
                    "reporter_uuid VARCHAR(36), " +
                    "reporter_name VARCHAR(16), " +
                    "initial_message TEXT, " +
                    "discord_channel_id VARCHAR(30), " +
                    "messages TEXT, " +
                    "is_open BOOLEAN, " +
                    "last_message_from_admin BOOLEAN DEFAULT FALSE, " +
                    "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP" +
                    ");";
            try (PreparedStatement statement = connection.prepareStatement(reportsTable)) {
                statement.executeUpdate();
            }

            // Upgrade schema (add last_message_from_admin if missing)
            try (PreparedStatement upgradeStmt = connection.prepareStatement(
                    "ALTER TABLE " + tablePrefix
                            + "reports ADD COLUMN IF NOT EXISTS last_message_from_admin BOOLEAN DEFAULT FALSE")) {
                upgradeStmt.executeUpdate();
            } catch (SQLException ignored) {
                // If the column already exists, some DB configurations might still throw, or
                // older mariadb versions don't support IF NOT EXISTS
                // So fallback without IF NOT EXISTS but catch duplicate column error
                try (PreparedStatement upgradeFallback = connection.prepareStatement(
                        "ALTER TABLE " + tablePrefix
                                + "reports ADD COLUMN last_message_from_admin BOOLEAN DEFAULT FALSE")) {
                    upgradeFallback.executeUpdate();
                } catch (SQLException ignoreFallback) {
                }
            }

            // Shared config table for multi-server sync
            String configTable = "CREATE TABLE IF NOT EXISTS " + tablePrefix + "config (" +
                    "config_key VARCHAR(64) PRIMARY KEY, " +
                    "config_value TEXT, " +
                    "updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP" +
                    ");";
            try (PreparedStatement statement = connection.prepareStatement(configTable)) {
                statement.executeUpdate();
            }

        } catch (SQLException e) {
            plugin.getLogger().severe("Could not create tables! Error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // --- Config Sync Operations ---

    public void saveConfigToDb(String key, String value) {
        if (dataSource == null)
            return;

        CompletableFuture.runAsync(() -> {
            try (Connection connection = getConnection();
                    PreparedStatement statement = connection.prepareStatement(
                            "INSERT INTO " + tablePrefix
                                    + "config (config_key, config_value) VALUES (?, ?) ON DUPLICATE KEY UPDATE config_value = ?")) {
                statement.setString(1, key);
                statement.setString(2, value);
                statement.setString(3, value);
                statement.executeUpdate();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public String getConfigFromDb(String key) {
        if (dataSource == null)
            return null;

        try (Connection connection = getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT config_value FROM " + tablePrefix + "config WHERE config_key = ?")) {
            statement.setString(1, key);
            java.sql.ResultSet rs = statement.executeQuery();
            if (rs.next()) {
                return rs.getString("config_value");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public java.util.Map<String, String> getAllConfigFromDb() {
        java.util.Map<String, String> config = new java.util.HashMap<>();
        if (dataSource == null)
            return config;

        try (Connection connection = getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT config_key, config_value FROM " + tablePrefix + "config")) {
            java.sql.ResultSet rs = statement.executeQuery();
            while (rs.next()) {
                config.put(rs.getString("config_key"), rs.getString("config_value"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return config;
    }

    public void disconnect() {
        dbExecutor.shutdown();
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }

    public Connection getConnection() throws SQLException {
        if (dataSource == null) {
            throw new SQLException("Database is not connected.");
        }
        return dataSource.getConnection();
    }

    // --- Link Operations ---

    public java.util.Map<java.util.UUID, String> loadLinks() {
        java.util.Map<java.util.UUID, String> links = new java.util.HashMap<>();
        if (dataSource == null)
            return links;

        try (Connection connection = getConnection();
                PreparedStatement statement = connection
                        .prepareStatement("SELECT uuid, discord_id FROM " + tablePrefix + "users")) {

            java.sql.ResultSet resultSet = statement.executeQuery();
            while (resultSet.next()) {
                links.put(java.util.UUID.fromString(resultSet.getString("uuid")), resultSet.getString("discord_id"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return null;
        }
        return links;
    }

    public void saveLink(java.util.UUID uuid, String discordId, String username) {
        if (dataSource == null)
            return;

        CompletableFuture.runAsync(() -> {
            try (Connection connection = getConnection();
                    PreparedStatement statement = connection.prepareStatement(
                            "INSERT INTO " + tablePrefix
                                    + "users (uuid, discord_id, discord_username) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE discord_id = ?, discord_username = ?")) {
                statement.setString(1, uuid.toString());
                statement.setString(2, discordId);
                statement.setString(3, username);
                statement.setString(4, discordId);
                statement.setString(5, username);
                statement.executeUpdate();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public void deleteLink(java.util.UUID uuid) {
        if (dataSource == null)
            return;

        CompletableFuture.runAsync(() -> {
            try (Connection connection = getConnection();
                    PreparedStatement statement = connection
                            .prepareStatement("DELETE FROM " + tablePrefix + "users WHERE uuid = ?")) {
                statement.setString(1, uuid.toString());
                statement.executeUpdate();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public void removeLink(java.util.UUID uuid) {
        deleteLink(uuid);
    }

    // --- Report Operations ---

    public java.util.Map<Integer, com.discordlink.managers.Report> loadReports() {
        java.util.Map<Integer, com.discordlink.managers.Report> reports = new java.util.HashMap<>();
        if (dataSource == null)
            return reports;

        try (Connection connection = getConnection();
                PreparedStatement statement = connection.prepareStatement("SELECT * FROM " + tablePrefix + "reports")) {

            java.sql.ResultSet resultSet = statement.executeQuery();
            com.google.gson.Gson gson = new com.google.gson.Gson();

            while (resultSet.next()) {
                int id = resultSet.getInt("id");
                String uuidStr = resultSet.getString("reporter_uuid");
                String name = resultSet.getString("reporter_name");
                String initialMessage = resultSet.getString("initial_message");
                String channelId = resultSet.getString("discord_channel_id");
                boolean isOpen = resultSet.getBoolean("is_open");
                boolean lastMessageFromAdmin = false;
                try {
                    lastMessageFromAdmin = resultSet.getBoolean("last_message_from_admin");
                } catch (SQLException ignore) {
                    // Column might not be ready in some edge cases during restart
                }
                String messagesJson = resultSet.getString("messages");

                com.discordlink.managers.Report report = new com.discordlink.managers.Report(id,
                        java.util.UUID.fromString(uuidStr), name, initialMessage);
                report.setDiscordChannelId(channelId);
                report.setOpen(isOpen);
                report.setLastMessageFromAdmin(lastMessageFromAdmin);

                if (messagesJson != null && !messagesJson.isEmpty()) {
                    java.util.List<String> msgs = gson.fromJson(messagesJson,
                            new com.google.gson.reflect.TypeToken<java.util.List<String>>() {
                            }.getType());
                    if (msgs != null) {
                        for (String msg : msgs) {
                            report.addMessage(msg);
                        }
                    }
                }
                reports.put(id, report);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return reports;
    }

    public void saveReport(com.discordlink.managers.Report report) {
        if (dataSource == null)
            return;

        CompletableFuture.runAsync(() -> {
            try (Connection connection = getConnection();
                    PreparedStatement statement = connection.prepareStatement(
                            "INSERT INTO " + tablePrefix
                                    + "reports (id, reporter_uuid, reporter_name, initial_message, discord_channel_id, messages, is_open, last_message_from_admin) VALUES (?, ?, ?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE discord_channel_id = ?, messages = ?, is_open = ?, last_message_from_admin = ?")) {

                com.google.gson.Gson gson = new com.google.gson.Gson();
                String messagesJson = gson.toJson(report.getMessages());

                statement.setInt(1, report.getReportId());
                statement.setString(2, report.getPlayerUuid().toString());
                statement.setString(3, report.getPlayerName());
                statement.setString(4, report.getInitialMessage());
                statement.setString(5, report.getDiscordChannelId());
                statement.setString(6, messagesJson);
                statement.setBoolean(7, report.isOpen());
                statement.setBoolean(8, report.isLastMessageFromAdmin());

                // Update part
                statement.setString(9, report.getDiscordChannelId());
                statement.setString(10, messagesJson);
                statement.setBoolean(11, report.isOpen());
                statement.setBoolean(12, report.isLastMessageFromAdmin());

                statement.executeUpdate();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public void deleteReport(int id) {
        if (dataSource == null)
            return;
        CompletableFuture.runAsync(() -> {
            try (Connection connection = getConnection();
                    PreparedStatement statement = connection
                            .prepareStatement("DELETE FROM " + tablePrefix + "reports WHERE id = ?")) {
                statement.setInt(1, id);
                statement.executeUpdate();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }, dbExecutor);
    }

    public int getMaxReportId() {
        if (dataSource == null)
            return 0;
        try (Connection connection = getConnection();
                PreparedStatement statement = connection
                        .prepareStatement("SELECT MAX(id) FROM " + tablePrefix + "reports")) {
            java.sql.ResultSet rs = statement.executeQuery();
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    public String getTablePrefix() {
        return tablePrefix;
    }

    public HikariDataSource getDataSource() {
        return dataSource;
    }
}
