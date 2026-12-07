package ru.kotland.klrestart.api;

import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Fired before the restart chain is executed (scheduled or manual).
 * Cancelling the event cancels the restart: the plugin reports "cancelled",
 * schedules the next slot and fires {@link KLRestartCancelledEvent}.
 */
public class KLRestartPreRestartEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final String slotKey;
    private final String trigger;
    private boolean cancelled;

    public KLRestartPreRestartEvent(String slotKey, String trigger) {
        this.slotKey = slotKey;
        this.trigger = trigger;
    }

    /** "yyyy-MM-ddTHH:mm" of the slot, or "manual" for /klrestart now. */
    public String getSlotKey() {
        return slotKey;
    }

    /** "scheduled" | "manual" | "late". */
    public String getTrigger() {
        return trigger;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
