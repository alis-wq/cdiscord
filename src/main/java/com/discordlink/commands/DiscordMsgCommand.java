package com.discordlink.commands;

import com.discordlink.core.DiscordLinkPlugin;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class DiscordMsgCommand implements CommandExecutor, TabCompleter {

    private final DiscordLinkPlugin plugin;

    public DiscordMsgCommand(DiscordLinkPlugin plugin) {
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
            sender.sendMessage("§cKullanım: /" + label + " <kanal_id> <mesaj>");
            sender.sendMessage("§7Örnek: /" + label + " 123456789012345678 Merhaba dünya!");
            return true;
        }

        String channelId = args[0];

        // Validate channel ID format
        if (!channelId.matches("\\d{17,20}")) {
            sender.sendMessage("§cGeçersiz kanal ID! Discord kanal ID'si 17-20 haneli bir sayıdır.");
            sender.sendMessage(
                    "§7Kanal ID'sini almak için Discord'da kanala sağ tıklayıp 'Kanal Kimliğini Kopyala' seçin.");
            return true;
        }

        // Build message from remaining args
        StringBuilder messageBuilder = new StringBuilder();
        for (int i = 1; i < args.length; i++) {
            if (i > 1)
                messageBuilder.append(" ");
            messageBuilder.append(args[i]);
        }
        String message = messageBuilder.toString();

        // Send message to channel
        plugin.getDiscordManager().sendChannelMessage(channelId, message,
                success -> {
                    sender.sendMessage("§a✅ Mesaj kanala gönderildi! §7(" + channelId + ")");
                },
                failure -> {
                    sender.sendMessage("§c❌ Mesaj gönderilemedi: " + failure);
                });

        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        return completions;
    }
}
