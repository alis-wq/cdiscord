package com.discordlink.hooks;

import org.bukkit.Bukkit;

import java.util.UUID;

/**
 * Soft-dependency hook for LuckPerms.
 * If LuckPerms is not installed, all methods gracefully return defaults.
 */
public class LuckPermsHook {

    private static boolean available = false;

    static {
        try {
            Class.forName("net.luckperms.api.LuckPermsProvider");
            available = Bukkit.getPluginManager().isPluginEnabled("LuckPerms");
        } catch (ClassNotFoundException e) {
            available = false;
        }
    }

    public static boolean isAvailable() {
        return available;
    }

    /**
     * LuckPerms meta'dan belirtilen key'in değerini çeker.
     */
    public static String getMetaValue(UUID uuid, String key, String defaultValue) {
        if (!available)
            return defaultValue;
        try {
            net.luckperms.api.LuckPerms lp = net.luckperms.api.LuckPermsProvider.get();
            net.luckperms.api.model.user.User user = lp.getUserManager().getUser(uuid);
            if (user == null)
                return defaultValue;

            String value = user.getCachedData().getMetaData().getMetaValue(key);
            return value != null ? value : defaultValue;
        } catch (Exception e) {
            return defaultValue;
        }
    }

    /**
     * Oyuncunun dilini LuckPerms grup adından tespit eder.
     * Grup adları: insan_en, insan_tr, admin_en, admin_tr vb.
     * _en ile biten grup varsa → "EN"
     * _tr ile biten grup varsa → "TR"
     * Bulunamazsa → "N/A"
     */
    public static String getPlayerLanguage(UUID uuid) {
        if (!available)
            return "N/A";
        try {
            net.luckperms.api.LuckPerms lp = net.luckperms.api.LuckPermsProvider.get();
            net.luckperms.api.model.user.User user = lp.getUserManager().getUser(uuid);
            if (user == null)
                return "N/A";

            // Oyuncunun tüm inherited gruplarını kontrol et
            for (net.luckperms.api.node.Node node : user.getNodes()) {
                if (node instanceof net.luckperms.api.node.types.InheritanceNode) {
                    String groupName = ((net.luckperms.api.node.types.InheritanceNode) node).getGroupName()
                            .toLowerCase();
                    if (groupName.endsWith("_en"))
                        return "EN";
                    if (groupName.endsWith("_tr"))
                        return "TR";
                }
            }

            return "N/A";
        } catch (Exception e) {
            return "N/A";
        }
    }
}
