package ru.kotland.klrestart.api;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/** Restart was cancelled (by command, API, or another listener to PreRestartEvent). */
public class KLRestartCancelledEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final String slotKey;
    private final String reason;

    public KLRestartCancelledEvent(String slotKey, String reason) {
        this.slotKey = slotKey;
        this.reason = reason;
    }

    public String getSlotKey() {
        return slotKey;
    }

    public String getReason() {
        return reason;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
