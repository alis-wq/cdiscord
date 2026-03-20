package com.discordlink.discord;

import com.discordlink.core.DiscordLinkPlugin;
import net.dv8tion.jda.api.JDA;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

public class DiscordQueue {

    private final DiscordLinkPlugin plugin;
    private final DiscordManager discordManager;
    private final Queue<Runnable> taskQueue = new ConcurrentLinkedQueue<>();
    private boolean isProcessing = false;

    public DiscordQueue(DiscordLinkPlugin plugin, DiscordManager discordManager) {
        this.plugin = plugin;
        this.discordManager = discordManager;
        startQueueWorker();
    }

    public void add(Runnable task) {
        taskQueue.add(task);
    }

    private void startQueueWorker() {
        new BukkitRunnable() {
            @Override
            public void run() {
                processQueue();
            }
        }.runTaskTimerAsynchronously(plugin, 20L, 20L); // Her 1 saniyede bir kontrol et
    }

    private void processQueue() {
        if (isProcessing)
            return;

        JDA jda = discordManager.getJda();
        if (jda == null || jda.getStatus() != JDA.Status.CONNECTED) {
            // Eğer bağlı değilse, işlem yapma ve bekle (kuyrukta birikir)
            return;
        }

        isProcessing = true;
        try {
            int processed = 0;
            int maxPerCycle = 5; // Rate limit: max 5 task per cycle
            while (!taskQueue.isEmpty() && processed < maxPerCycle) {
                Runnable task = taskQueue.poll();
                if (task != null) {
                    try {
                        task.run();
                        processed++;
                    } catch (Exception e) {
                        plugin.getLogger().warning("Kuyruktaki görev çalıştırılırken hata: " + e.getMessage());
                        e.printStackTrace();
                    }
                }
            }
        } finally {
            isProcessing = false;
        }
    }

    public int getQueueSize() {
        return taskQueue.size();
    }
}
