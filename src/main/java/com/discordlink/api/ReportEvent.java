package com.discordlink.api;

import com.discordlink.managers.Report;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Rapor oluşturulduğunda tetiklenen olay
 */
public class ReportEvent extends Event {
    private static final HandlerList handlers = new HandlerList();
    private final Report report;

    public ReportEvent(Report report) {
        this.report = report;
    }

    public Report getReport() {
        return report;
    }

    @Override
    public HandlerList getHandlers() {
        return handlers;
    }

    public static HandlerList getHandlerList() {
        return handlers;
    }
}
