package com.discordlink.managers;

import com.discordlink.core.DiscordLinkPlugin;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class LinkManager {

    private final DiscordLinkPlugin plugin;
    private FileConfiguration linkConfig;
    private File linkFile;
    private final Map<UUID, String> linkedAccounts = new HashMap<>(); // UUID -> Discord ID
    private final Map<String, UUID> codeMap = new HashMap<>(); // Code -> UUID
    private final Map<String, String> discordCodes = new HashMap<>(); // Code -> DiscordID

    public LinkManager(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
        loadLinkedAccounts();
    }

    public void loadLinkedAccounts() {
        linkFile = new File(plugin.getDataFolder(), "linked_accounts.yml");
        if (!linkFile.exists()) {
            try {
                linkFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("Could not create linked_accounts.yml: " + e.getMessage());
            }
        }
        linkConfig = YamlConfiguration.loadConfiguration(linkFile);

        Map<UUID, String> currentLinks = new HashMap<>();

        // Load from YAML (compatibility)
        if (linkConfig.contains("linked")) {
            for (String uuidStr : linkConfig.getConfigurationSection("linked").getKeys(false)) {
                String discordId = linkConfig.getString("linked." + uuidStr);
                try {
                    currentLinks.put(UUID.fromString(uuidStr), discordId);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        // Load from Database (Multi-server sync)
        if (plugin.getDatabaseManager() != null && plugin.getDatabaseManager().getDataSource() != null) {
            Map<UUID, String> dbLinks = plugin.getDatabaseManager().loadLinks();
            if (dbLinks != null) {
                // DB is source of truth for multi-server sync
                currentLinks.clear();
                currentLinks.putAll(dbLinks);
                plugin.getLogger().info("Synchronized " + dbLinks.size() + " links from database (Source of Truth).");
            }
        }

        synchronized (linkedAccounts) {
            linkedAccounts.clear();
            linkedAccounts.putAll(currentLinks);
        }

        plugin.getLogger().info("Loaded " + linkedAccounts.size() + " total linked accounts.");
    }

    public String generateCode(UUID uuid) {
        String code = UUID.randomUUID().toString().substring(0, 6);
        codeMap.put(code, uuid);

        // Expire code after 5 minutes
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> codeMap.remove(code), 20 * 60 * 5);

        return code;
    }

    public UUID getPlayerByCode(String code) {
        return codeMap.get(code);
    }

    public UUID getUuidFromToken(String token) {
        return getPlayerByCode(token);
    }

    public void removeWebToken(String token) {
        removeCode(token);
    }

    public void addDiscordCode(String code, String discordId) {
        discordCodes.put(code, discordId);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> discordCodes.remove(code), 20 * 60 * 5);
    }

    public String getCodeOwner(String code) {
        return discordCodes.get(code);
    }

    public void removeCode(String code) {
        String discordId = discordCodes.remove(code);
        if (discordId != null) {
            codeTimestamps.remove(discordId);
        }
        codeMap.remove(code);
    }

    public void removeCodeByDiscordId(String discordId) {
        discordCodes.values().removeIf(val -> val.equals(discordId));
    }

    public void linkAccount(UUID uuid, String discordId) {
        linkedAccounts.put(uuid, discordId);

        // Save to Database (Multi-server sync)
        if (plugin.getDatabaseManager() != null && plugin.getDatabaseManager().getDataSource() != null) {
            String playerName = Bukkit.getOfflinePlayer(uuid).getName();
            plugin.getDatabaseManager().saveLink(uuid, discordId, playerName != null ? playerName : "Unknown");
        }

        saveData();
    }

    public void unlinkAccount(UUID uuid) {
        linkedAccounts.remove(uuid);

        // Delete from Database
        if (plugin.getDatabaseManager() != null && plugin.getDatabaseManager().getDataSource() != null) {
            plugin.getDatabaseManager().deleteLink(uuid);
        }

        saveData();
    }

    public boolean isLinked(UUID uuid) {
        return linkedAccounts.containsKey(uuid);
    }

    public boolean isDiscordLinked(String discordId) {
        return linkedAccounts.containsValue(discordId);
    }

    public String getDiscordId(UUID uuid) {
        return linkedAccounts.get(uuid);
    }

    public UUID getMinecraftUuid(String discordId) {
        for (Map.Entry<UUID, String> entry : linkedAccounts.entrySet()) {
            if (entry.getValue().equals(discordId)) {
                return entry.getKey();
            }
        }
        return null;
    }

    public void saveData() {
        if (linkConfig == null)
            return;

        linkConfig.set("linked", null); // Clear old
        for (Map.Entry<UUID, String> entry : linkedAccounts.entrySet()) {
            linkConfig.set("linked." + entry.getKey().toString(), entry.getValue());
        }

        try {
            linkConfig.save(linkFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save linked_accounts.yml: " + e.getMessage());
        }
    }

    public Map<UUID, String> getLinkedAccounts() {
        return Collections.unmodifiableMap(linkedAccounts);
    }

    public Map<UUID, String> getAllLinks() {
        return getLinkedAccounts();
    }

    public int getLinkedPlayerCount() {
        return linkedAccounts.size();
    }

    public Map<String, UUID> getAllCodes() {
        return Collections.unmodifiableMap(codeMap);
    }

    public Map<String, String> getAllDiscordCodes() {
        return Collections.unmodifiableMap(discordCodes);
    }

    // Discord Code Generation & Cooldowns
    private final Map<String, Long> buttonCooldowns = new HashMap<>(); // DiscordID -> Timestamp
    private final Map<String, Long> codeTimestamps = new HashMap<>(); // DiscordID -> Timestamp for active code

    public String generateCode(String discordId) {
        String code = UUID.randomUUID().toString().substring(0, 6);
        addDiscordCode(code, discordId);
        codeTimestamps.put(discordId, System.currentTimeMillis());
        return code;
    }

    public Long getCodeTimestamp(String discordId) {
        return codeTimestamps.get(discordId);
    }

    public long getButtonCooldown(String discordId) {
        return buttonCooldowns.getOrDefault(discordId, 0L);
    }

    public void setButtonCooldown(String discordId) {
        buttonCooldowns.put(discordId, System.currentTimeMillis());
    }

    public String getActiveCode(String discordId) {
        for (Map.Entry<String, String> entry : discordCodes.entrySet()) {
            if (entry.getValue().equals(discordId)) {
                return entry.getKey();
            }
        }
        return null;
    }

    public void cleanupExpiredCodes() {
        // Handled by scheduler, but manual cleanup method if needed
    }
}
