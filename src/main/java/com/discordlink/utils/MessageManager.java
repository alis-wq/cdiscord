package com.discordlink.utils;

import com.discordlink.core.DiscordLinkPlugin;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class MessageManager {

    private final DiscordLinkPlugin plugin;
    private FileConfiguration messagesConfig;
    private File messagesFile;

    public MessageManager(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
        saveDefaultMessages();
        reloadMessages();
    }

    public void reloadMessages() {
        String lang = plugin.getConfig().getString("language", "tr").toLowerCase();
        String fileName = "messages_" + lang + ".yml";

        // Ensure the file exists in the plugin folder
        messagesFile = new File(plugin.getDataFolder(), fileName);
        if (!messagesFile.exists()) {
            plugin.saveResource(fileName, false);
        }

        messagesConfig = YamlConfiguration.loadConfiguration(messagesFile);

        // Load defaults from the jar
        InputStream defConfigStream = plugin.getResource(fileName);
        if (defConfigStream != null) {
            messagesConfig.setDefaults(YamlConfiguration
                    .loadConfiguration(new InputStreamReader(defConfigStream, StandardCharsets.UTF_8)));
        }
    }

    public FileConfiguration getMessages() {
        if (messagesConfig == null) {
            reloadMessages();
        }
        return messagesConfig;
    }

    public void saveDefaultMessages() {
        // Handled in reloadMessages for current language
        String[] langs = { "tr", "en" };
        for (String lang : langs) {
            File f = new File(plugin.getDataFolder(), "messages_" + lang + ".yml");
            if (!f.exists()) {
                try {
                    plugin.saveResource("messages_" + lang + ".yml", false);
                } catch (Exception ignored) {
                }
            }
        }
    }

    public java.awt.Color parseHexColorToAwt(String hex) {
        if (hex == null || hex.isEmpty()) {
            return java.awt.Color.GRAY;
        }
        try {
            if (!hex.startsWith("#")) {
                hex = "#" + hex;
            }
            return java.awt.Color.decode(hex);
        } catch (Exception e) {
            return java.awt.Color.GRAY;
        }
    }

    public String translateColors(String message) {
        if (message == null)
            return null;
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("&#([A-Fa-f0-9]{6})");
        java.util.regex.Matcher matcher = pattern.matcher(message);
        StringBuffer buffer = new StringBuffer();

        while (matcher.find()) {
            try {
                matcher.appendReplacement(buffer, net.md_5.bungee.api.ChatColor.of("#" + matcher.group(1)).toString());
            } catch (Exception e) {
                // Ignore parsing errors for unsupported versions or invalid codes
            }
        }
        matcher.appendTail(buffer);
        return org.bukkit.ChatColor.translateAlternateColorCodes('&', buffer.toString());
    }

    public String getMessage(String path) {
        String message = getMessages().getString(path);
        if (message == null) {
            return "Message not found: " + path;
        }
        String prefix = getMessages().getString("prefix", "");
        return translateColors(prefix + message);
    }

    public String getRawMessage(String path) {
        String message = getMessages().getString(path);
        if (message == null) {
            return path;
        }
        return translateColors(message);
    }
}
