package com.discordlink.listeners;

import com.discordlink.core.DiscordLinkPlugin;
import com.discordlink.gui.SetupGUI;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class SetupListener implements Listener {

    private final DiscordLinkPlugin plugin;
    private final SetupGUI gui;
    private final Map<UUID, String> editingPlayers = new HashMap<>();

    public SetupListener(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
        this.gui = new SetupGUI(plugin);
    }

    public void openGui(Player player) {
        gui.open(player);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        String title = event.getView().getTitle();

        if (title.equals("CDiscord Setup")) {
            handlePage1Click(event);
        } else if (title.equals("CDiscord Setup - Advanced")) {
            handlePage2Click(event);
        }
    }

    private void handlePage1Click(InventoryClickEvent event) {
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player))
            return;
        Player player = (Player) event.getWhoClicked();
        int slot = event.getSlot();

        String editingKey = null;
        String editingName = null;

        switch (slot) {
            case 11:
                editingKey = "bot_token";
                editingName = "Bot Token";
                break;
            case 13:
                editingKey = "guild_id";
                editingName = "Guild ID";
                break;
            case 15:
                editingKey = "bot_activity";
                editingName = "Bot Activity";
                break;
            case 20: // Language Toggle
                String currentLang = plugin.getConfig().getString("language", "tr");
                String nextLang = currentLang.equalsIgnoreCase("tr") ? "en" : "tr";
                plugin.getConfig().set("language", nextLang);
                plugin.saveConfig();
                plugin.getMessageManager().reloadMessages();
                player.sendMessage("§aLanguage changed to: §e" + nextLang.toUpperCase());
                gui.openPage1(player);
                return;
            case 22: // Logs Toggle
                boolean currentLogs = plugin.getConfig().getBoolean("logs_enabled", true);
                plugin.getConfig().set("logs_enabled", !currentLogs);
                plugin.saveConfig();
                player.sendMessage("§aLogs are now: " + (!currentLogs ? "§aENABLED" : "§cDISABLED"));
                gui.openPage1(player);
                return;
            case 24:
                editingKey = "log_channel_id";
                editingName = "Log Channel ID";
                break;
            case 29:
                editingKey = "ticket_category_id";
                editingName = "Ticket Category ID";
                break;
            case 31:
                editingKey = "closed_ticket_category_id";
                editingName = "Closed Category ID";
                break;
            case 33:
                editingKey = "archive_category_id";
                editingName = "Archive Category ID";
                break;
            case 38:
                editingKey = "support_role_id";
                editingName = "Support Role ID";
                break;
            case 42:
                editingKey = "admin_discord_id";
                editingName = "Admin User ID";
                break;
            case 49: // Reload
                applyAndReload(player);
                return;
            case 50: // Next Page → Advanced
                gui.openPage2(player);
                return;
        }

        if (editingKey != null) {
            startEditing(player, editingKey, editingName);
        }
    }

    private void handlePage2Click(InventoryClickEvent event) {
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player))
            return;
        Player player = (Player) event.getWhoClicked();
        int slot = event.getSlot();

        String editingKey = null;
        String editingName = null;

        switch (slot) {
            // ---- OAuth2 ----
            case 11:
                editingKey = "oauth2.client_id";
                editingName = "OAuth2 Client ID";
                break;
            case 12:
                editingKey = "oauth2.client_secret";
                editingName = "OAuth2 Client Secret";
                break;
            case 13:
                editingKey = "oauth2.redirect_uri";
                editingName = "OAuth2 Redirect URI";
                break;
            case 14:
                editingKey = "oauth2.scope";
                editingName = "OAuth2 Scope";
                break;

            // ---- Transcript ----
            case 20: // Transcript Enabled Toggle
                boolean trEnabled = plugin.getConfig().getBoolean("transcript.enabled", true);
                plugin.getConfig().set("transcript.enabled", !trEnabled);
                plugin.saveConfig();
                player.sendMessage("§aTranscript is now: " + (!trEnabled ? "§aENABLED" : "§cDISABLED"));
                gui.openPage2(player);
                return;
            case 21:
                editingKey = "transcript.port";
                editingName = "Transcript Port";
                break;
            case 22:
                editingKey = "transcript.base_url";
                editingName = "Transcript Base URL";
                break;
            case 23:
                editingKey = "transcript.token_expiry_hours";
                editingName = "Token Expiry (hours)";
                break;

            // ---- Database ----
            case 29: // Database Enabled Toggle
                boolean dbEnabled = plugin.getConfig().getBoolean("database.enabled", false);
                plugin.getConfig().set("database.enabled", !dbEnabled);
                plugin.saveConfig();
                player.sendMessage("§aDatabase is now: " + (!dbEnabled ? "§aENABLED" : "§cDISABLED"));
                gui.openPage2(player);
                return;
            case 30:
                editingKey = "database.host";
                editingName = "DB Host";
                break;
            case 31:
                editingKey = "database.port";
                editingName = "DB Port";
                break;
            case 32:
                editingKey = "database.database";
                editingName = "DB Name";
                break;
            case 33:
                editingKey = "database.user";
                editingName = "DB User";
                break;
            case 34:
                editingKey = "database.password";
                editingName = "DB Password";
                break;
            case 35:
                editingKey = "database.table-prefix";
                editingName = "DB Table Prefix";
                break;

            // ---- Controls ----
            case 48: // Back to Page 1
                gui.openPage1(player);
                return;
            case 49: // Reload
                applyAndReload(player);
                return;
        }

        if (editingKey != null) {
            startEditing(player, editingKey, editingName);
        }
    }

    private void startEditing(Player player, String key, String name) {
        player.closeInventory();
        editingPlayers.put(player.getUniqueId(), key);
        player.sendMessage("§aEditing: §e" + name);
        player.sendMessage("§7Type the new value in chat. Type 'cancel' to cancel.");
    }

    private void applyAndReload(Player player) {
        player.closeInventory();
        player.sendMessage("§aReloading plugin and restarting bot...");
        plugin.saveConfig();
        plugin.reloadConfig();
        plugin.getDiscordManager().reload();
        player.sendMessage("§aDone!");
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        if (!editingPlayers.containsKey(event.getPlayer().getUniqueId()))
            return;

        Player player = event.getPlayer();
        String key = editingPlayers.remove(player.getUniqueId());
        String value = event.getMessage();

        event.setCancelled(true);

        if (value.equalsIgnoreCase("cancel")) {
            player.sendMessage("§cCancelled.");
        } else {
            // Handle numeric values for port fields
            if (key.endsWith(".port") || key.equals("transcript.token_expiry_hours")) {
                try {
                    int numVal = Integer.parseInt(value);
                    plugin.getConfig().set(key, numVal);
                } catch (NumberFormatException e) {
                    player.sendMessage("§cInvalid number! Please try again.");
                    return;
                }
            } else {
                plugin.getConfig().set(key, value);
            }
            plugin.saveConfig();
            player.sendMessage("§aUpdated " + key + " to: " + value);
        }

        // Re-open GUI (sync)
        plugin.getServer().getScheduler().runTask(plugin, () -> gui.open(player));
    }
}
