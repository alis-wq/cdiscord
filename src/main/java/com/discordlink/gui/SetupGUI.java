package com.discordlink.gui;

import com.discordlink.core.DiscordLinkPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public class SetupGUI {

        private final DiscordLinkPlugin plugin;

        public SetupGUI(DiscordLinkPlugin plugin) {
                this.plugin = plugin;
        }

        public void open(Player player) {
                openPage1(player);
        }

        public void openPage1(Player player) {
                Inventory inv = Bukkit.createInventory(null, 54, "CDiscord Setup");

                // Bot Token
                inv.setItem(11, createItem(Material.NAME_TAG, "§eBot Token",
                                "§7Current: " + maskToken(plugin.getConfig().getString("bot_token")),
                                "", "§aClick to edit"));

                // Guild ID
                inv.setItem(13, createItem(Material.OAK_SIGN, "§eGuild ID",
                                "§7Current: " + plugin.getConfig().getString("guild_id"),
                                "", "§aClick to edit"));

                // Activity
                inv.setItem(15, createItem(Material.PAPER, "§eBot Activity",
                                "§7Current: " + plugin.getConfig().getString("bot_activity"),
                                "", "§aClick to edit"));

                // ---- Config ----

                // Language
                String currentLang = plugin.getConfig().getString("language", "tr").toUpperCase();
                inv.setItem(20, createItem(Material.BOOK, "§eLanguage",
                                "§7Current: §6" + currentLang,
                                "", "§aClick to toggle TR/EN"));

                // Logs Enabled
                boolean logsEnabled = plugin.getConfig().getBoolean("logs_enabled", true);
                inv.setItem(22, createItem(logsEnabled ? Material.LIME_DYE : Material.GRAY_DYE, "§eLogs Enabled",
                                "§7Current: " + (logsEnabled ? "§aEnabled" : "§cDisabled"),
                                "", "§aClick to toggle"));

                // Log Channel ID
                inv.setItem(24, createItem(Material.BOOKSHELF, "§eLog Channel ID",
                                "§7Current: " + plugin.getConfig().getString("log_channel_id", "Not set"),
                                "", "§aClick to edit"));

                // ---- IDs ----

                // Ticket Category
                inv.setItem(29, createItem(Material.CHEST, "§eTicket Category ID",
                                "§7Current: " + plugin.getConfig().getString("ticket_category_id"),
                                "", "§aClick to edit"));

                // Closed Ticket Category
                inv.setItem(31, createItem(Material.ENDER_CHEST, "§eClosed Ticket Category ID",
                                "§7Current: " + plugin.getConfig().getString("closed_ticket_category_id"),
                                "", "§aClick to edit"));

                // Archive Category
                inv.setItem(33, createItem(Material.BARREL, "§eArchive Category ID",
                                "§7Current: " + plugin.getConfig().getString("archive_category_id"),
                                "", "§aClick to edit"));

                // ---- Roles ----

                // Support Role
                inv.setItem(38, createItem(Material.IRON_HELMET, "§eSupport Role ID",
                                "§7Current: " + plugin.getConfig().getString("support_role_id"),
                                "", "§aClick to edit"));

                // Admin User ID
                inv.setItem(42, createItem(Material.GOLDEN_HELMET, "§eAdmin User ID",
                                "§7Current: " + plugin.getConfig().getString("admin_discord_id"),
                                "", "§aClick to edit"));

                // ---- Controls ----

                // Next Page
                inv.setItem(50, createItem(Material.ARROW, "§b§lAdvanced Settings ➡",
                                "§7OAuth2, Transcript, Database"));

                // Reload/Apply
                inv.setItem(49, createItem(Material.EMERALD_BLOCK, "§a§lAPPLY & RELOAD",
                                "§7Click to save config and", "§7restart the bot."));

                player.openInventory(inv);
        }

        public void openPage2(Player player) {
                Inventory inv = Bukkit.createInventory(null, 54, "CDiscord Setup - Advanced");

                // ---- OAuth2 ----
                inv.setItem(10, createItem(Material.TRIPWIRE_HOOK, "§d§lOAuth2 Settings",
                                "§7Discord account linking"));

                inv.setItem(11, createItem(Material.NAME_TAG, "§eOAuth2 Client ID",
                                "§7Current: " + maskToken(plugin.getConfig().getString("oauth2.client_id", "")),
                                "", "§aClick to edit"));

                inv.setItem(12, createItem(Material.PAPER, "§eOAuth2 Client Secret",
                                "§7Current: " + maskToken(plugin.getConfig().getString("oauth2.client_secret", "")),
                                "", "§aClick to edit"));

                inv.setItem(13, createItem(Material.OAK_SIGN, "§eOAuth2 Redirect URI",
                                "§7Current: " + plugin.getConfig().getString("oauth2.redirect_uri", "Not set"),
                                "", "§aClick to edit"));

                inv.setItem(14, createItem(Material.BOOK, "§eOAuth2 Scope",
                                "§7Current: " + plugin.getConfig().getString("oauth2.scope", "identify guilds"),
                                "", "§aClick to edit"));

                // ---- Transcript ----
                inv.setItem(19, createItem(Material.WRITABLE_BOOK, "§e§lTranscript Settings",
                                "§7Ticket transcript web viewer"));

                boolean transcriptEnabled = plugin.getConfig().getBoolean("transcript.enabled", true);
                inv.setItem(20, createItem(transcriptEnabled ? Material.LIME_DYE : Material.GRAY_DYE,
                                "§eTranscript Enabled",
                                "§7Current: " + (transcriptEnabled ? "§aEnabled" : "§cDisabled"),
                                "", "§aClick to toggle"));

                inv.setItem(21, createItem(Material.COMPASS, "§eTranscript Port",
                                "§7Current: §6" + plugin.getConfig().getInt("transcript.port", 8082),
                                "", "§aClick to edit"));

                inv.setItem(22, createItem(Material.MAP, "§eTranscript Base URL",
                                "§7Current: " + plugin.getConfig().getString("transcript.base_url", "Not set"),
                                "", "§aClick to edit"));

                inv.setItem(23, createItem(Material.CLOCK, "§eToken Expiry (hours)",
                                "§7Current: §6" + plugin.getConfig().getInt("transcript.token_expiry_hours", 48),
                                "", "§aClick to edit"));

                // ---- Database ----
                inv.setItem(28, createItem(Material.CHEST_MINECART, "§6§lDatabase Settings",
                                "§7MySQL multi-server sync"));

                boolean dbEnabled = plugin.getConfig().getBoolean("database.enabled", false);
                inv.setItem(29, createItem(dbEnabled ? Material.LIME_DYE : Material.GRAY_DYE, "§eDatabase Enabled",
                                "§7Current: " + (dbEnabled ? "§aEnabled" : "§cDisabled"),
                                "", "§aClick to toggle"));

                inv.setItem(30, createItem(Material.IRON_INGOT, "§eDB Host",
                                "§7Current: " + plugin.getConfig().getString("database.host", "localhost"),
                                "", "§aClick to edit"));

                inv.setItem(31, createItem(Material.GOLD_INGOT, "§eDB Port",
                                "§7Current: §6" + plugin.getConfig().getInt("database.port", 3306),
                                "", "§aClick to edit"));

                inv.setItem(32, createItem(Material.DIAMOND, "§eDB Name",
                                "§7Current: " + plugin.getConfig().getString("database.database", "cdiscord"),
                                "", "§aClick to edit"));

                inv.setItem(33, createItem(Material.EMERALD, "§eDB User",
                                "§7Current: " + plugin.getConfig().getString("database.user", "root"),
                                "", "§aClick to edit"));

                inv.setItem(34, createItem(Material.REDSTONE, "§eDB Password",
                                "§7Current: " + maskToken(plugin.getConfig().getString("database.password", "")),
                                "", "§aClick to edit"));

                inv.setItem(35, createItem(Material.LAPIS_LAZULI, "§eDB Table Prefix",
                                "§7Current: " + plugin.getConfig().getString("database.table-prefix", "dl_"),
                                "", "§aClick to edit"));

                // ---- Controls ----

                // Back to Page 1
                inv.setItem(48, createItem(Material.ARROW, "§c§l⬅ Back to Main",
                                "§7Return to basic settings"));

                // Reload/Apply
                inv.setItem(49, createItem(Material.EMERALD_BLOCK, "§a§lAPPLY & RELOAD",
                                "§7Click to save config and", "§7restart the bot."));

                player.openInventory(inv);
        }

        private ItemStack createItem(Material material, String name, String... lore) {
                ItemStack item = new ItemStack(material);
                ItemMeta meta = item.getItemMeta();
                meta.setDisplayName(name);
                List<String> loreList = new ArrayList<>();
                for (String s : lore)
                        loreList.add(s);
                meta.setLore(loreList);
                item.setItemMeta(meta);
                return item;
        }

        private String maskToken(String token) {
                if (token == null || token.length() < 10)
                        return "****";
                return token.substring(0, 5) + "..." + token.substring(token.length() - 5);
        }
}
