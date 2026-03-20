package com.discordlink.managers;

import com.discordlink.core.DiscordLinkPlugin;

import java.io.File;
import java.util.*;
import java.util.stream.Collectors;

public class ReportManager {
    private final Map<Integer, Report> reports = new HashMap<>();
    private final Map<UUID, Integer> activeReports = new HashMap<>();
    private final DiscordLinkPlugin plugin;
    private final File storageFile;
    private int nextId = 1;
    private volatile boolean needsSave = false;

    public void markNeedsSave() {
        this.needsSave = true;
    }

    private org.bukkit.scheduler.BukkitTask saveTask;
    private final Set<UUID> mutedAdmins = new HashSet<>();

    public ReportManager(DiscordLinkPlugin plugin) {
        this.plugin = plugin;
        this.storageFile = new File(plugin.getDataFolder(), "reports.yml");
        loadReports();
        syncReportsFromDb(); // Initialize nextId and reports from DB

        if (!plugin.getConfig().getBoolean("database.enabled", false)) {
            startSaveTask();
        }
    }

    private void startSaveTask() {
        saveTask = plugin.getServer().getScheduler().runTaskTimerAsynchronously(plugin, () -> {
            if (needsSave) {
                needsSave = false;
                performYamlSave();
            }
        }, 100L, 100L); // 5 saniyede bir kontrol et
    }

    public void disable() {
        if (saveTask != null) {
            saveTask.cancel();
        }
        if (needsSave && !plugin.getConfig().getBoolean("database.enabled", false)) {
            performYamlSave(); // Kapatılırken son kez kaydet
        }
    }

    /**
     * Toggle admin notification mute. Returns true if now muted, false if unmuted.
     */
    public boolean toggleMuteAdmin(UUID uuid) {
        if (mutedAdmins.contains(uuid)) {
            mutedAdmins.remove(uuid);
            return false;
        } else {
            mutedAdmins.add(uuid);
            return true;
        }
    }

    public boolean isAdminMuted(UUID uuid) {
        return mutedAdmins.contains(uuid);
    }

    public Report createReport(UUID uuid, String name, String message) {
        Report report;
        synchronized (reports) {
            // Find the first missing ID > 0 without explicit while loop (Minimum Excluded
            // value - MEX)
            int reportId = java.util.stream.IntStream.rangeClosed(1, reports.size() + 1)
                    .filter(i -> !reports.containsKey(i))
                    .findFirst()
                    .orElse(1);

            if (reportId >= nextId) {
                nextId = reportId + 1;
            }

            report = new Report(reportId, uuid, name, message);

            // Phase 4: Capture location and language if player is online
            org.bukkit.entity.Player onlinePlayer = org.bukkit.Bukkit.getPlayer(uuid);
            if (onlinePlayer != null && onlinePlayer.isOnline()) {
                org.bukkit.Location loc = onlinePlayer.getLocation();
                report.setLocation(loc.getWorld().getName(), loc.getX(), loc.getY(), loc.getZ());
            }
            report.setLanguage(com.discordlink.hooks.LuckPermsHook.getPlayerLanguage(uuid));

            reports.put(report.getReportId(), report);
            activeReports.put(uuid, report.getReportId());
        }

        if (plugin.getDatabaseManager() != null) {
            plugin.getDatabaseManager().saveReport(report);
        }
        saveReports();

        // Notify admins in-game
        String rawAdminMsg = plugin.getMessageManager().getMessages().getString("report.new_admin_broadcast");
        if (rawAdminMsg == null || rawAdminMsg.isEmpty()) {
            rawAdminMsg = "&8[&bCDiscord&8] &e📢 YENİ DESTEK TALEBİ! &7Gönderen: &a{player} &7Sebep: &f{reason} &7ID: &b#{id}";
        }

        rawAdminMsg = rawAdminMsg.replace("{player}", name)
                .replace("{reason}", message)
                .replace("{id}", String.valueOf(report.getReportId()));

        final String adminMsg = plugin.getMessageManager().translateColors(rawAdminMsg);

        for (org.bukkit.entity.Player p : plugin.getServer().getOnlinePlayers()) {
            if (p.hasPermission("rapor.admin") && !mutedAdmins.contains(p.getUniqueId())) {
                p.sendMessage(adminMsg.split("\n"));
            }
        }

        return report;
    }

    public Report getReport(int id) {
        synchronized (reports) {
            return reports.get(id);
        }
    }

    public Report getPlayerActiveReport(UUID uuid) {
        synchronized (reports) {
            Integer id = activeReports.get(uuid);
            return id != null ? reports.get(id) : null;
        }
    }

    public List<Report> getOpenReports() {
        synchronized (reports) {
            return reports.values().stream().filter(Report::isOpen).collect(Collectors.toList());
        }
    }

    public void addMessage(int reportId, String message, boolean fromAdmin) {
        synchronized (reports) {
            Report report = reports.get(reportId);
            if (report != null) {
                report.addMessage(message);
                report.setLastMessageFromAdmin(fromAdmin);
                if (plugin.getDatabaseManager() != null) {
                    plugin.getDatabaseManager().saveReport(report);
                }
                saveReports();
            }
        }
    }

    public void closeReport(int reportId) {
        synchronized (reports) {
            Report report = reports.get(reportId);
            if (report != null) {
                report.setOpen(false);
                activeReports.remove(report.getPlayerUuid());
                if (plugin.getDatabaseManager() != null) {
                    plugin.getDatabaseManager().saveReport(report);
                }
                saveReports();
            }
        }
    }

    public void setReportChannel(int reportId, String channelId) {
        synchronized (reports) {
            Report report = reports.get(reportId);
            if (report != null) {
                report.setDiscordChannelId(channelId);
                if (plugin.getDatabaseManager() != null) {
                    plugin.getDatabaseManager().saveReport(report);
                }
                saveReports();
            }
        }
    }

    public Report getReportByChannel(String channelId) {
        synchronized (reports) {
            return reports.values().stream()
                    .filter(r -> channelId.equals(r.getDiscordChannelId()))
                    .findFirst().orElse(null);
        }
    }

    private void loadReports() {
        if (!storageFile.exists())
            return;
        org.bukkit.configuration.file.YamlConfiguration config = org.bukkit.configuration.file.YamlConfiguration
                .loadConfiguration(storageFile);
        if (config.contains("reports")) {
            for (String idStr : config.getConfigurationSection("reports").getKeys(false)) {
                try {
                    int id = Integer.parseInt(idStr);
                    UUID playerUuid = UUID.fromString(config.getString("reports." + idStr + ".uuid"));
                    String name = config.getString("reports." + idStr + ".name");
                    String initialMsg = config.getString("reports." + idStr + ".initialMessage");

                    Report r = new Report(id, playerUuid, name, initialMsg);
                    r.setDiscordChannelId(config.getString("reports." + idStr + ".discordChannelId"));
                    r.setOpen(config.getBoolean("reports." + idStr + ".open", true));
                    r.setLastMessageFromAdmin(config.getBoolean("reports." + idStr + ".lastMessageFromAdmin", false));

                    List<String> messages = config.getStringList("reports." + idStr + ".messages");
                    for (String msg : messages) {
                        r.addMessage(msg);
                    }
                    reports.put(id, r);
                    if (r.isOpen()) {
                        activeReports.put(playerUuid, id);
                    }
                    if (id >= nextId)
                        nextId = id + 1;
                } catch (Exception e) {
                    plugin.getLogger().warning("Failed to load YAML report " + idStr);
                }
            }
        }
    }

    public void saveReports() {
        if (plugin.getConfig().getBoolean("database.enabled", false))
            return;

        // Sadece bayrağı kaldır, asenkron timer task 5 saniyede bir topluca kaydedecek
        needsSave = true;
    }

    private void performYamlSave() {
        org.bukkit.configuration.file.YamlConfiguration config = new org.bukkit.configuration.file.YamlConfiguration();

        // Veriyi güvenli bir şekilde al
        synchronized (reports) {
            for (Report r : reports.values()) {
                String path = "reports." + r.getReportId();
                config.set(path + ".uuid", r.getPlayerUuid().toString());
                config.set(path + ".name", r.getPlayerName());
                config.set(path + ".initialMessage", r.getInitialMessage());
                config.set(path + ".discordChannelId", r.getDiscordChannelId());
                config.set(path + ".open", r.isOpen());
                config.set(path + ".lastMessageFromAdmin", r.isLastMessageFromAdmin());
                config.set(path + ".messages", new ArrayList<>(r.getMessages())); // Copy to avoid concurrent
                                                                                  // modification
            }
        }

        // Diske yazma işlemini yap
        try {
            config.save(storageFile);
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to save reports to YAML: " + e.getMessage());
        }
    }

    public void syncReportsFromDb() {
        if (plugin.getDatabaseManager() == null || plugin.getDatabaseManager().getDataSource() == null)
            return;

        Map<Integer, Report> dbReports = plugin.getDatabaseManager().loadReports();
        if (dbReports == null)
            return;

        synchronized (reports) {
            reports.clear();
            activeReports.clear();
            reports.putAll(dbReports);

            // nextId'yi en yüksek ID + 1 yap
            int maxId = 0;
            for (Report r : dbReports.values()) {
                if (r.getReportId() > maxId)
                    maxId = r.getReportId();
                if (r.isOpen()) {
                    activeReports.put(r.getPlayerUuid(), r.getReportId());
                }
            }
            if (maxId >= nextId) {
                nextId = maxId + 1;
            }
        }
    }

    public void syncActiveReport(UUID uuid, int id) {
        activeReports.put(uuid, id);
    }

    public Report findFirstOpenReport(UUID uuid) {
        return reports.values().stream()
                .filter(r -> r.getPlayerUuid().equals(uuid) && r.isOpen())
                .findFirst().orElse(null);
    }

    public String getPlayerChannelId(UUID uuid) {
        Report r = findFirstOpenReport(uuid);
        return r != null ? r.getDiscordChannelId() : null;
    }

    public void deleteReport(int id) {
        synchronized (reports) {
            Report r = reports.remove(id);
            if (r != null)
                activeReports.remove(r.getPlayerUuid());
        }
        if (plugin.getDatabaseManager() != null) {
            plugin.getDatabaseManager().deleteReport(id);
        }
        saveReports();
    }

    public int getOpenReportCount() {
        return (int) reports.values().stream().filter(Report::isOpen).count();
    }

    /**
     * Bir raporu tekrar açar ve durumunu kaydeder
     */
    public void reopenReport(int reportId) {
        synchronized (reports) {
            Report report = reports.get(reportId);
            if (report != null) {
                report.setOpen(true);
                activeReports.put(report.getPlayerUuid(), reportId);
                if (plugin.getDatabaseManager() != null) {
                    plugin.getDatabaseManager().saveReport(report);
                }
                saveReports();
            }
        }
    }
}
