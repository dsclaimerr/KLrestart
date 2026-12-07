package ru.kotland.klrestart.api;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/** Fired when a warning threshold is reached (before sending to chat/title). Not cancellable. */
public class KLRestartWarningEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final long thresholdSeconds;
    private final String slotKey;
    private final long remainingSeconds;

    public KLRestartWarningEvent(long thresholdSeconds, String slotKey, long remainingSeconds) {
        this.thresholdSeconds = thresholdSeconds;
        this.slotKey = slotKey;
        this.remainingSeconds = remainingSeconds;
    }

    public long getThresholdSeconds() {
        return thresholdSeconds;
    }

    public String getSlotKey() {
        return slotKey;
    }

    public long getRemainingSeconds() {
        return remainingSeconds;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
