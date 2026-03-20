package com.discordlink.managers;

import com.discordlink.core.DiscordLinkPlugin;
import org.bukkit.configuration.file.FileConfiguration;

import java.io.File;

public class ConfigManager {

    private final DiscordLinkPlugin plugin;
    private FileConfiguration config;

    public ConfigManager(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
        reloadConfig();
    }

    public void reloadConfig() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        this.config = plugin.getConfig();
    }

    public FileConfiguration getConfig() {
        return config;
    }

    public String getClientId() {
        return config.getString("oauth2.client_id");
    }

    public String getClientSecret() {
        return config.getString("oauth2.client_secret");
    }

    public String getRedirectUri() {
        return config.getString("oauth2.redirect_uri");
    }

    public String getScope() {
        return config.getString("oauth2.scope", "identify");
    }

    public int getSetupPort() {
        return config.getInt("setup_port", 8080);
    }

    public String getBotToken() {
        return config.getString("bot_token");
    }

    public String getGuildId() {
        return config.getString("guild_id");
    }
}
