package com.discordlink.managers;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class Report {
    private final int reportId;
    private final UUID playerUuid;
    private final String playerName;
    private final String initialMessage;
    private final Instant createdAt;
    private final List<String> messages;
    private final Map<String, String> discordMessageMap; // discordMsgId -> formattedMsg
    private boolean open;
    private String discordChannelId;
    private boolean lastMessageFromAdmin;

    // Phase 4: Location tracking
    private String world;
    private double x, y, z;

    // Phase 4: LuckPerms language
    private String language;

    // Phase 4: Discord-first identity
    private String discordOpenerName;
    private boolean openedFromDiscord;

    public Report(int reportId, UUID playerUuid, String playerName, String initialMessage) {
        this.reportId = reportId;
        this.playerUuid = playerUuid;
        this.playerName = playerName;
        this.initialMessage = initialMessage;
        this.createdAt = Instant.now();
        this.messages = new ArrayList<>();
        this.discordMessageMap = new HashMap<>();
        this.open = true;
        this.lastMessageFromAdmin = false;
    }

    public int getReportId() {
        return reportId;
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public String getPlayerName() {
        return playerName;
    }

    public String getInitialMessage() {
        return initialMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<String> getMessages() {
        return messages;
    }

    public boolean isOpen() {
        return open;
    }

    public void setOpen(boolean open) {
        this.open = open;
    }

    public String getDiscordChannelId() {
        return discordChannelId;
    }

    public void setDiscordChannelId(String discordChannelId) {
        this.discordChannelId = discordChannelId;
    }

    public boolean isLastMessageFromAdmin() {
        return lastMessageFromAdmin;
    }

    public void setLastMessageFromAdmin(boolean lastMessageFromAdmin) {
        this.lastMessageFromAdmin = lastMessageFromAdmin;
    }

    public void addMessage(String message) {
        this.messages.add(message);
    }

    public void addMessage(String discordMessageId, String message) {
        this.messages.add(message);
        if (discordMessageId != null) {
            this.discordMessageMap.put(discordMessageId, message);
        }
    }

    /**
     * Discord'dan silinen mesajı kaldır.
     * 
     * @return true if removed
     */
    public boolean removeByDiscordMessageId(String discordMessageId) {
        String msg = discordMessageMap.remove(discordMessageId);
        if (msg != null) {
            messages.remove(msg);
            return true;
        }
        return false;
    }

    // --- Location ---
    public String getWorld() {
        return world;
    }

    public void setWorld(String world) {
        this.world = world;
    }

    public double getX() {
        return x;
    }

    public void setX(double x) {
        this.x = x;
    }

    public double getY() {
        return y;
    }

    public void setY(double y) {
        this.y = y;
    }

    public double getZ() {
        return z;
    }

    public void setZ(double z) {
        this.z = z;
    }

    public void setLocation(String world, double x, double y, double z) {
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public String getLocationString() {
        if (world == null)
            return "N/A";
        return world + ": " + (int) x + ", " + (int) y + ", " + (int) z;
    }

    // --- Language ---
    public String getLanguage() {
        return language != null ? language : "N/A";
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    // --- Discord-First ---
    public String getDiscordOpenerName() {
        return discordOpenerName;
    }

    public void setDiscordOpenerName(String discordOpenerName) {
        this.discordOpenerName = discordOpenerName;
    }

    public boolean isOpenedFromDiscord() {
        return openedFromDiscord;
    }

    public void setOpenedFromDiscord(boolean openedFromDiscord) {
        this.openedFromDiscord = openedFromDiscord;
    }

    /** Returns the display name based on ticket source */
    public String getDisplayName() {
        if (openedFromDiscord && discordOpenerName != null) {
            return discordOpenerName;
        }
        return playerName;
    }
}
