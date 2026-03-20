package com.discordlink.hooks;

import com.discordlink.core.DiscordLinkPlugin;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

public class DiscordLinkExpansion extends PlaceholderExpansion {

    private final DiscordLinkPlugin plugin;

    public DiscordLinkExpansion(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "discordlink";
    }

    @Override
    public @NotNull String getAuthor() {
        return "AgeOfMC";
    }

    @Override
    public @NotNull String getVersion() {
        return "1.0";
    }

    @Override
    public boolean persist() {
        return true; // This is required or else PlaceholderAPI will unregister the Expansion on
                     // reload
    }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) {
            return "";
        }

        if (params.equalsIgnoreCase("is_linked")) {
            return plugin.getLinkManager().isLinked(player.getUniqueId()) ? "Eşleşmiş" : "Eşleşmemiş";
        }

        if (params.equalsIgnoreCase("discord_id")) {
            String discordId = plugin.getLinkManager().getDiscordId(player.getUniqueId());
            return discordId != null ? discordId : "Yok";
        }

        if (params.equalsIgnoreCase("active_reports")) {
            return String.valueOf(plugin.getReportManager().getOpenReports().size());
        }

        return null; // Placeholder is unknown by the Expansion
    }
}
