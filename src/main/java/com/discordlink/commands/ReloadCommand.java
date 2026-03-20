package com.discordlink.commands;

import com.discordlink.core.DiscordLinkPlugin;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class ReloadCommand implements CommandExecutor {

    private final DiscordLinkPlugin plugin;

    public ReloadCommand(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("discord.admin")) {
            sender.sendMessage("§c§l[CDiscord] §cBu komutu kullanma yetkiniz yok!");
            return true;
        }

        sender.sendMessage("§b§l[CDiscord] §eConfig yeniden yükleniyor...");

        // Reload ConfigManager (which also reloads Bukkit config)
        plugin.getConfigManager().reloadConfig();

        // Reload messages
        plugin.getMessageManager().reloadMessages();

        sender.sendMessage("§b§l[CDiscord] §aConfig yeniden yüklendi!");

        // Restart Web Servers (to apply setup_port changes)
        sender.sendMessage("§b§l[CDiscord] §eWeb sunucuları yeniden başlatılıyor...");
        plugin.startLinkServer();
        plugin.startTranscriptServer();

        // Restart Discord bot with new config
        sender.sendMessage("§b§l[CDiscord] §eDiscord botu yeniden başlatılıyor...");

        if (plugin.getDiscordManager() != null) {
            plugin.getDiscordManager().reload();
            sender.sendMessage("§b§l[CDiscord] §aDiscord botu yeniden başlatıldı!");
        } else {
            sender.sendMessage("§b§l[CDiscord] §cDiscord manager bulunamadı!");
        }

        sender.sendMessage("§b§l[CDiscord] §a✅ Reload tamamlandı!");
        return true;
    }
}
