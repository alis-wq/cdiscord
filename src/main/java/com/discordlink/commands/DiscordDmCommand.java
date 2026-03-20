package com.discordlink.commands;

import com.discordlink.core.DiscordLinkPlugin;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class DiscordDmCommand implements CommandExecutor, TabCompleter {

    private final DiscordLinkPlugin plugin;

    public DiscordDmCommand(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("discord.admin")) {
            sender.sendMessage("§cBu komutu kullanma yetkiniz yok!");
            return true;
        }

        if (!plugin.isConfigured()) {
            sender.sendMessage("§cPlugin henüz yapılandırılmamış!");
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage("§cKullanım: /" + label + " <discord_kullanıcı_adı veya ID> <mesaj>");
            sender.sendMessage("§7Örnek: /" + label + " Grumm#1234 Merhaba!");
            sender.sendMessage("§7Örnek: /" + label + " 123456789012345678 Merhaba!");
            return true;
        }

        String discordTarget = args[0];

        // Build message from remaining args
        StringBuilder messageBuilder = new StringBuilder();
        for (int i = 1; i < args.length; i++) {
            if (i > 1)
                messageBuilder.append(" ");
            messageBuilder.append(args[i]);
        }
        String message = messageBuilder.toString();

        String senderName = (sender instanceof Player) ? sender.getName() : "Console";

        // Check if the target is a numeric Discord ID
        if (discordTarget.matches("\\d{17,20}")) {
            // Direct Discord ID
            sendDm(sender, discordTarget, senderName, message);
        } else {
            // Discord username - search guild members
            sender.sendMessage("§7Discord kullanıcısı aranıyor: §f" + discordTarget + "§7...");
            plugin.getDiscordManager().findMemberByName(discordTarget,
                    member -> {
                        String discordId = member.getId();
                        sendDm(sender, discordId, senderName, message);
                    },
                    error -> {
                        sender.sendMessage("§c❌ Discord kullanıcısı bulunamadı: " + discordTarget);
                    });
        }

        return true;
    }

    private void sendDm(CommandSender sender, String discordId, String senderName, String message) {
        plugin.getDiscordManager().sendDirectTextMessage(discordId,
                "📩 **" + senderName + "** tarafından mesaj:\n\n" + message,
                success -> {
                    sender.sendMessage("§a✅ DM başarıyla gönderildi! §7(" + discordId + ")");
                },
                failure -> {
                    sender.sendMessage("§c❌ DM gönderilemedi: " + failure);
                });
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        // No tab completion for Discord names (can't easily fetch from Discord)
        return completions;
    }
}
