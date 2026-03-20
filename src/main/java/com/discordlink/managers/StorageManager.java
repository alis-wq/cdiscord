package com.discordlink.managers;

import com.discordlink.core.DiscordLinkPlugin;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public class StorageManager {

    private final DiscordLinkPlugin plugin;
    private File dataFile;
    private FileConfiguration dataConfig;

    public StorageManager(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
        this.dataFile = new File(plugin.getDataFolder(), "data.yml");
        if (!dataFile.exists()) {
            try {
                dataFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().log(Level.SEVERE, "Could not create data.yml", e);
            }
        }
        this.dataConfig = YamlConfiguration.loadConfiguration(dataFile);
    }

    public void saveLinks(Map<UUID, String> linkedAccounts) {
        dataConfig.set("links", null); // Clear old data
        for (Map.Entry<UUID, String> entry : linkedAccounts.entrySet()) {
            dataConfig.set("links." + entry.getKey().toString(), entry.getValue());
        }
        saveConfig();
    }

    public Map<UUID, String> loadLinks() {
        Map<UUID, String> links = new HashMap<>();
        if (dataConfig.contains("links")) {
            for (String uuidStr : dataConfig.getConfigurationSection("links").getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(uuidStr);
                    String discordId = dataConfig.getString("links." + uuidStr);
                    links.put(uuid, discordId);
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("Invalid UUID in data.yml: " + uuidStr);
                }
            }
        }
        return links;
    }

    private void saveConfig() {
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not save data.yml", e);
        }
    }
}
