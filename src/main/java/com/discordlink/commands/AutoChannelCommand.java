package com.discordlink.commands;

import com.discordlink.core.DiscordLinkPlugin;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;

/**
 * /autothread ekle <id> | sil <id> | liste | temizle
 * /autoreaction ekle <id> | sil <id> | liste | temizle
 */
public class AutoChannelCommand implements CommandExecutor {

    private final DiscordLinkPlugin plugin;
    private final String configKey;
    private final String featureName;

    public AutoChannelCommand(DiscordLinkPlugin plugin, String configKey, String featureName) {
        this.plugin = plugin;
        this.configKey = configKey;
        this.featureName = featureName;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("discord.admin")) {
            sender.sendMessage("§cBu komutu kullanma yetkiniz yok!");
            return true;
        }

        List<String> channels = new ArrayList<>(plugin.getConfig().getStringList(configKey));
        // Remove empty strings from list
        channels.removeIf(s -> s == null || s.isEmpty());

        if (args.length == 0) {
            showUsage(sender, label, channels);
            return true;
        }

        String sub = args[0].toLowerCase();

        switch (sub) {
            case "ekle":
            case "add": {
                if (args.length < 2) {
                    sender.sendMessage("§cKullanım: §f/" + label + " ekle <kanal_id>");
                    return true;
                }
                String id = args[1];
                if (!id.matches("\\d{17,20}")) {
                    sender.sendMessage("§cGeçersiz kanal ID! 17-20 haneli bir sayı olmalıdır.");
                    return true;
                }
                if (channels.contains(id)) {
                    sender.sendMessage("§eBu kanal zaten listede: §b" + id);
                    return true;
                }
                channels.add(id);
                save(channels);
                sender.sendMessage("§a✅ " + featureName + " kanalı eklendi: §b" + id);
                break;
            }

            case "sil":
            case "remove": {
                if (args.length < 2) {
                    sender.sendMessage("§cKullanım: §f/" + label + " sil <kanal_id>");
                    return true;
                }
                String id = args[1];
                if (channels.remove(id)) {
                    save(channels);
                    sender.sendMessage("§a✅ " + featureName + " kanalı silindi: §b" + id);
                } else {
                    sender.sendMessage("§cBu kanal listede bulunamadı: §b" + id);
                }
                break;
            }

            case "liste":
            case "list": {
                if (channels.isEmpty()) {
                    sender.sendMessage("§e" + featureName + " §7için kanal ayarlanmamış.");
                } else {
                    sender.sendMessage("§e" + featureName + " kanalları:");
                    for (int i = 0; i < channels.size(); i++) {
                        sender.sendMessage("  §b" + (i + 1) + ". §f" + channels.get(i));
                    }
                }
                break;
            }

            case "temizle":
            case "clear": {
                channels.clear();
                save(channels);
                sender.sendMessage("§a✅ " + featureName + " tüm kanallar temizlendi.");
                break;
            }

            default:
                showUsage(sender, label, channels);
                break;
        }

        return true;
    }

    private void save(List<String> channels) {
        plugin.getConfig().set(configKey, channels);
        plugin.saveConfig();
    }

    private void showUsage(CommandSender sender, String label, List<String> channels) {
        sender.sendMessage("§6" + featureName + " §7— Aktif kanal sayısı: §b" + channels.size());
        sender.sendMessage("§7/" + label + " ekle <kanal_id> §8— Kanal ekle");
        sender.sendMessage("§7/" + label + " sil <kanal_id> §8— Kanal sil");
        sender.sendMessage("§7/" + label + " liste §8— Kayıtlı kanalları göster");
        sender.sendMessage("§7/" + label + " temizle §8— Tüm kanalları sil");
    }
}
