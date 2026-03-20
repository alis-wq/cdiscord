package com.discordlink.managers;

import com.discordlink.core.DiscordLinkPlugin;
import net.dv8tion.jda.api.EmbedBuilder;

import java.awt.Color;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

public class BatchedLogger {
    private final DiscordLinkPlugin plugin;
    private final Queue<String> logQueue = new ConcurrentLinkedQueue<>();
    private int taskId = -1;

    public BatchedLogger(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
        startBatchTask();
    }

    public void log(String message) {
        logQueue.offer(message);
    }

    private void startBatchTask() {
        if (taskId != -1) {
            plugin.getServer().getScheduler().cancelTask(taskId);
        }

        // Run every 5 seconds (100 ticks)
        taskId = plugin.getServer().getScheduler().runTaskTimerAsynchronously(plugin, () -> {
            if (logQueue.isEmpty()) {
                return;
            }

            List<String> batch = new ArrayList<>();
            int currentLength = 0;

            String nextLog;
            while ((nextLog = logQueue.poll()) != null) {
                if (currentLength + nextLog.length() + 1 > 4000) {
                    // Embed description limit is 4096, leave some margin.
                    // Put it back if it exceeds (though poll() already removed it, so we re-offer
                    // it to the front? No, just offer it back at the end, it's fine)
                    logQueue.offer(nextLog);
                    break;
                }
                batch.add(nextLog);
                currentLength += nextLog.length() + 1; // +1 for newline
            }

            if (!batch.isEmpty()) {
                sendBatchToDiscord(batch);
            }

        }, 100L, 100L).getTaskId();
    }

    private void sendBatchToDiscord(List<String> batch) {
        EmbedBuilder eb = new EmbedBuilder();
        eb.setTitle("📊 Server Logs (Batched)");
        eb.setColor(Color.GRAY);
        eb.setTimestamp(Instant.now());

        StringBuilder description = new StringBuilder();
        for (String log : batch) {
            description.append(log).append("\n");
        }

        eb.setDescription(description.toString());
        plugin.getDiscordManager().sendEventLog(eb);
    }

    public void shutdown() {
        if (taskId != -1) {
            plugin.getServer().getScheduler().cancelTask(taskId);
        }
        // Flush remaining logs before shutting down
        if (!logQueue.isEmpty()) {
            List<String> remaining = new ArrayList<>();
            while (!logQueue.isEmpty()) {
                remaining.add(logQueue.poll());
            }
            sendBatchToDiscord(remaining);
        }
    }
}
