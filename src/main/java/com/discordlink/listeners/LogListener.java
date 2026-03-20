package com.discordlink.listeners;

import com.discordlink.core.DiscordLinkPlugin;
import net.dv8tion.jda.api.EmbedBuilder;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.awt.Color;

public class LogListener implements Listener {

    private final DiscordLinkPlugin plugin;

    public LogListener(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!plugin.getConfig().getBoolean("log_events.join", true))
            return;

        Player player = event.getPlayer();
        plugin.getBatchedLogger().log("📥 **" + player.getName() + "** joined the server.");
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (!plugin.getConfig().getBoolean("log_events.quit", true))
            return;

        Player player = event.getPlayer();
        plugin.getBatchedLogger().log("📤 **" + player.getName() + "** left the server.");
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        if (!plugin.getConfig().getBoolean("log_events.death", true))
            return;

        Player player = event.getEntity();
        String deathMessage = event.getDeathMessage() != null ? event.getDeathMessage() : (player.getName() + " died.");

        plugin.getBatchedLogger().log("☠️ " + deathMessage);
    }

    @EventHandler
    public void onKill(EntityDeathEvent event) {
        if (!plugin.getConfig().getBoolean("log_events.kill", true))
            return;
        if (!(event.getEntity() instanceof Player))
            return; // Only log player deaths here if caused by another entity?
        // Actually PlayerDeathEvent already covers most cases.
        // But maybe we want specific "Player Killed Player" log.

        Player victim = (Player) event.getEntity();
        Player killer = victim.getKiller();

        if (killer != null) {
            plugin.getBatchedLogger().log("⚔️ **" + killer.getName() + "** killed **" + victim.getName() + "**");
        }
    }
}
