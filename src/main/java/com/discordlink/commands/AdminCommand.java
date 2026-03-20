package com.discordlink.commands;

import com.discordlink.core.DiscordLinkPlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

import java.util.Map;
import java.util.UUID;

public class AdminCommand implements CommandExecutor {

    private final DiscordLinkPlugin plugin;

    public AdminCommand(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("discord.admin")) {
            sender.sendMessage(plugin.getMessageManager().getMessage("general.no_permission"));
            return true;
        }

        if (label.equalsIgnoreCase("unlinkplayer")) {
            return handleUnlinkPlayer(sender, args);
        } else if (label.equalsIgnoreCase("listlinks")) {
            return handleListLinks(sender);
        } else if (label.equalsIgnoreCase("clearcode")) {
            return handleClearCode(sender, args);
        } else if (label.equalsIgnoreCase("activecodes")) {
            return handleActiveCodes(sender);
        }

        return false;
    }

    @SuppressWarnings("deprecation")
    private boolean handleUnlinkPlayer(CommandSender sender, String[] args) {
        if (args.length != 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /unlinkplayer <player>");
            return true;
        }

        String targetName = args[0];
        OfflinePlayer target = Bukkit.getOfflinePlayer(targetName);

        if (!plugin.getLinkManager().isLinked(target.getUniqueId())) {
            // Eğer normalde bağlı görünmüyorsa ama "Force Unlink" deneniyorsa,
            // LinkManager'ın yeni cleanup'ı devrede olacak.
            // Sadece bilgilendirme mesajı atıp devam ediyoruz.
            sender.sendMessage(ChatColor.YELLOW + "⚠️ " + targetName
                    + " normal şartlarda bağlı görünmüyor. 'Force Cleanup' yapılıyor...");
        }

        // isLinked false olsa bile unlinkAccount çağırıyoruz ki 'Zombie' linkleri
        // temizlesin.
        plugin.getLinkManager().unlinkAccount(target.getUniqueId());

        sender.sendMessage(ChatColor.GREEN + "✅ " + targetName + "'s connection forcibly removed.");
        return true;
    }

    private boolean handleListLinks(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "═══════ ALL LINKED ACCOUNTS ═══════");
        Map<UUID, String> links = plugin.getLinkManager().getAllLinks();
        int count = 0;

        for (Map.Entry<UUID, String> entry : links.entrySet()) {
            count++;
            OfflinePlayer p = Bukkit.getOfflinePlayer(entry.getKey());
            String name = p.getName() != null ? p.getName() : "Unknown (" + entry.getKey() + ")";
            sender.sendMessage(ChatColor.YELLOW + "" + count + ". " + ChatColor.WHITE + name + ChatColor.GRAY + " <-> "
                    + ChatColor.WHITE + entry.getValue());
        }

        if (count == 0) {
            sender.sendMessage(ChatColor.GRAY + "No linked accounts.");
        } else {
            sender.sendMessage(ChatColor.GREEN + "═══════ TOTAL: " + count + " ═══════");
        }
        return true;
    }

    @SuppressWarnings("deprecation")
    private boolean handleClearCode(CommandSender sender, String[] args) {
        if (args.length != 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /clearcode <player_name|discord_id>");
            return true;
        }

        String input = args[0];

        // Try as player first
        OfflinePlayer player = Bukkit.getOfflinePlayer(input);
        // Note: getOfflinePlayer always returns an object. We check if they have played
        // or assume if they are online.
        // Logic: Check if input matches a linked player? No, clearcode is for ACTIVE
        // CODES.
        // If it's a player name, we resolve UUID -> check if linked? No, codes are
        // pre-link.
        // Wait, Skript logic:
        // 1. Try to find by player name. -> If player is set -> get discord ID from
        // linked -> clear code.
        // (This logic assumes the player is ALREADY linked but has an active code?
        // No, if they are linked they shouldn't have a code generally, but maybe they
        // do?
        // Actually Skript says: if player is set -> get discord id from linked -> clear
        // code.
        // This implies clearing a code for a user who IS LINKED? That's weird.
        // Let's look at Skript again:
        // Start: set {_player} to {_input} parsed as offline player
        // if {_player} is set: set {_discord.id} to {discord.linked::uuid}
        // This implies it only clears codes for ALREADY LINKED players who happen to
        // have a code?
        // Or maybe `parsed as offline player` works differently.
        // Actually, if I am trying to clear a code for someone who is trying to link, I
        // probably only have their Discord ID or I know who they are in game but they
        // aren't linked yet.
        // If they aren't linked, I can't look up their Discord ID from their MC name.
        // So searching by key player name ONLY works if they are already linked.

        // BUT, the skript also handles "Try as Discord ID".

        // Implementation:
        // 1. Check if input is a valid Discord ID (roughly numeric).
        // 2. Check if input matches a linked player -> Get Discord ID.

        String targetDiscordId = null;

        // Check if input is a linked player
        if (player.hasPlayedBefore() || player.isOnline()) { // Simple heuristic
            if (plugin.getLinkManager().isLinked(player.getUniqueId())) {
                targetDiscordId = plugin.getLinkManager().getDiscordId(player.getUniqueId());
            }
        }

        // If not found via player link, treat input as Discord ID directly
        if (targetDiscordId == null) {
            targetDiscordId = input;
        }

        // Now try to clear code for targetDiscordId
        String code = plugin.getLinkManager().getActiveCode(targetDiscordId);

        if (code != null) {
            plugin.getLinkManager().removeCode(targetDiscordId);
            sender.sendMessage(ChatColor.GREEN + "✅ Cleared active code for Discord ID " + targetDiscordId + " (Code: "
                    + code + ")");
        } else {
            // If we found a discord ID from a player link, but no code
            if (plugin.getLinkManager().isLinked(player.getUniqueId())
                    && targetDiscordId.equals(plugin.getLinkManager().getDiscordId(player.getUniqueId()))) {
                sender.sendMessage(ChatColor.RED + "❌ " + player.getName() + " has no active code.");
            } else {
                sender.sendMessage(ChatColor.RED + "❌ No active code found for '" + input + "'");
            }
        }
        return true;
    }

    private boolean handleActiveCodes(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "═══════ ACTIVE LINK CODES ═══════");
        Map<String, String> codes = plugin.getLinkManager().getAllDiscordCodes(); // Code -> DiscordID
        int count = 0;

        for (Map.Entry<String, String> entry : codes.entrySet()) {
            String code = entry.getKey();
            String discordId = entry.getValue();
            Long time = plugin.getLinkManager().getCodeTimestamp(discordId);

            String remainingStr = "Unknown";
            if (time != null) {
                long elapsed = System.currentTimeMillis() - time;
                long remaining = (10 * 60 * 1000) - elapsed;
                if (remaining < 0)
                    remaining = 0;
                long mins = remaining / 60000;
                long secs = (remaining % 60000) / 1000;
                remainingStr = mins + "m " + secs + "s";
            }

            count++;
            sender.sendMessage(ChatColor.YELLOW + "" + count + ". " + ChatColor.GRAY + "Discord: " + ChatColor.WHITE
                    + discordId + ChatColor.GRAY + " | Code: " + ChatColor.GREEN + code + ChatColor.GRAY
                    + " | Expires in: " + ChatColor.RED + remainingStr);
        }

        if (count == 0) {
            sender.sendMessage(ChatColor.GRAY + "No active codes.");
        } else {
            sender.sendMessage(ChatColor.GREEN + "═══════ TOTAL: " + count + " ═══════");
        }
        return true;
    }
}
