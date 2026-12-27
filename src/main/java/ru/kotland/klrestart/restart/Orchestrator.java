package ru.kotland.klrestart.restart;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandMap;
import org.bukkit.command.Command;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.entity.Player;
import ru.kotland.klrestart.KLrestartPlugin;
import ru.kotland.klrestart.api.KLRestartCancelledEvent;
import ru.kotland.klrestart.api.KLRestartPreRestartEvent;
import ru.kotland.klrestart.config.Config;
import ru.kotland.klrestart.schedule.SlotPlanner;
import ru.kotland.klrestart.schedule.WarningCursor;
import ru.kotland.klrestart.util.Durations;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Schedule state machine. Single calling loop — one task every 20 ticks
 * ({@link #onTick(long)}), inside — only long comparisons, no allocations in a
 * normal tick. All methods are called from the main thread.
 */
public final class Orchestrator {

    public enum Phase { IDLE, COUNTING, RESTARTING }

    private final KLrestartPlugin plugin;
    private final List<BukkitTask> pendingTasks = new ArrayList<>();

    private Phase phase = Phase.IDLE;
    private SlotPlanner.NextSlot plan;
    private WarningCursor cursor;
    private long planMidnightEpoch = Long.MAX_VALUE;
    private long lastNowSec = -1;

    private String pendingConfirmWord;
    private long pendingConfirmDeadlineSec;
    private String manualReason = "api";
    /** Guards startRestartSequence against re-entrancy: a listener of
     *  KLRestartPreRestartEvent that starts a second restart from inside the
     *  event (before the phase flips to RESTARTING) must not spawn a second
     *  sequence. */
    private boolean sequenceGuard;

    public Orchestrator(KLrestartPlugin plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------------ init

    /** Called on enable and reload: plans the next future slot from now.
     *  Slots that passed while the server was down are silently ignored — a fresh
     *  boot already did what a late restart would have. */
    public void init(long nowSec) {
        Config config = plugin.config();
        replan(nowSec);
        if (plan == null) {
            phase = Phase.IDLE;
            plugin.logger().info("[KLrestart] Schedule empty (or all slots blocked)");
            return;
        }
        phase = Phase.COUNTING;
        plugin.logger().info("[KLrestart] Next slot: " + plan.key()
                + " (epoch " + plan.epochSecond() + ")");
    }

    private void replan(long nowSec) {
        Config config = plugin.config();
        plan = SlotPlanner.nextSlot(zdt(nowSec), config.slots, config.zone, blocked());
        setupCursor(plan);
        planMidnightEpoch = SlotPlanner.nextMidnightEpoch(zdt(nowSec), config.zone);
    }

    private void setupCursor(SlotPlanner.NextSlot p) {
        if (p == null) {
            cursor = new WarningCursor(List.of());
            return;
        }
        List<Long> thresholds = p.slot().thresholds().isEmpty()
                ? plugin.config().globalThresholds
                : p.slot().thresholds();
        cursor = new WarningCursor(thresholds);
    }

    // ------------------------------------------------------------------ tick

    /** One task every 20 ticks: O(1) comparisons, no allocations in the normal case. */
    public void onTick(long nowSec) {
        Config config = plugin.config();
        if (config.debug) {
            plugin.logger().info("[KLrestart:debug] tick now=" + nowSec + " plan="
                    + (plan == null ? "null" : plan.key()) + " phase=" + phase
                    + " remaining=" + (plan == null ? -1 : plan.epochSecond() - nowSec));
        }
        // Time jump backwards
        if (lastNowSec >= 0 && nowSec < lastNowSec - 2) {
            plugin.logger().warning("[KLrestart] Detected system time rollback, re-planning");
            replan(nowSec);
            lastNowSec = nowSec;
            return;
        }
        lastNowSec = nowSec;
        // A restart already in progress must not be re-planned by the midnight check below.
        if (phase == Phase.RESTARTING) {
            return;
        }
        // Calendar day change in the time zone — single long comparison.
        // If the current plan is still due-now-or-future (e.g. a slot manually delayed
        // past midnight to a non-schedule time), keep it: replanning from "now" would
        // pick the next schedule slot and silently drop the delayed restart. Only
        // re-plan a missing or already-past plan, advancing the day marker otherwise.
        if (nowSec >= planMidnightEpoch) {
            if (plan != null && plan.epochSecond() >= nowSec) {
                planMidnightEpoch = SlotPlanner.nextMidnightEpoch(zdt(plan.epochSecond()), config.zone);
            } else {
                replan(nowSec);
                return;
            }
        }
        // Confirmation timeout for /now
        if (pendingConfirmWord != null && nowSec >= pendingConfirmDeadlineSec) {
            pendingConfirmWord = null;
            plugin.notifier().oneShot("confirm-expired", Map.of());
            return;
        }
        if (plan == null) {
            phase = Phase.IDLE;
            return;
        }
        long remaining = plan.epochSecond() - nowSec;
        if (remaining <= 0) {
            handleSlotDue(nowSec);
            return;
        }
        // Thresholds: in the final countdown a tick fires every threshold it has crossed
        // (several can be crossed if the tick "jumps", e.g. 6s → 4s fires 5s and 4s).
        while (cursor.isDue(remaining)) {
            long threshold = cursor.peek();
            plugin.notifier().warning(threshold, remaining, zdt(plan.epochSecond()), plan.key());
            cursor.advance();
        }
    }

    private void handleSlotDue(long nowSec) {
        Config config = plugin.config();
        if (config.skipWhenEmpty && Bukkit.getOnlinePlayers().isEmpty()) {
            plugin.state().markSkipped(plan.key(), nowSec);
            plugin.notifier().oneShot("skipped", values(plan, nowSec));
            advancePlan(nowSec);
            return;
        }
        // The pre-restart event is fired inside startRestartSequence() for every
        // trigger (scheduled and manual), so third-party plugins cannot be bypassed.
        startRestartSequence("scheduled");
    }

    /** Next slot after the current one (or IDLE if none left). */
    public void advancePlan(long nowSec) {
        Config config = plugin.config();
        plan = plan == null ? null : SlotPlanner.after(plan, config.slots, config.zone, blocked());
        setupCursor(plan);
        planMidnightEpoch = SlotPlanner.nextMidnightEpoch(zdt(nowSec), config.zone);
        if (plan == null) {
            phase = Phase.IDLE;
        }
    }

    // -------------------------------------------------------------- restart

    /**
     * Single entry point for every restart (scheduled, /now, API). Fires
     * {@link KLRestartPreRestartEvent} first: a cancellation aborts the sequence
     * before the phase changes, so the orchestrator stays usable afterwards.
     * A cancelled scheduled slot is consumed (advancePlan); a cancelled manual
     * start leaves the pending schedule untouched.
     * The event fires before the phase flips to RESTARTING, so a listener may
     * itself request a restart (re-entrancy); such a nested request is refused
     * by the {@code sequenceGuard} instead of spawning a second sequence.
     *
     * @return true — the restart sequence was started.
     */
    private boolean startRestartSequence(String reason) {
        if (sequenceGuard) {
            plugin.logger().warning("[KLrestart] Re-entrant restart request from "
                    + "KLRestartPreRestartEvent ignored — a sequence is already being started");
            return false;
        }
        sequenceGuard = true;
        try {
            Config config = plugin.config();
            String slotKey = "scheduled".equals(reason) && plan != null ? plan.key() : "manual";
            KLRestartPreRestartEvent pre = new KLRestartPreRestartEvent(slotKey, reason);
            Bukkit.getPluginManager().callEvent(pre);
            if (pre.isCancelled()) {
                fireCancelled("pre-restart-api", slotKey);
                if ("scheduled".equals(reason) && plan != null) {
                    long now = nowSec();
                    plugin.notifier().oneShot("cancelled", values(plan, now));
                    advancePlan(now);
                } else {
                    plugin.logger().info("[KLrestart] Restart (" + reason + ") aborted by "
                            + "KLRestartPreRestartEvent; scheduled slot kept");
                }
                return false;
            }
            phase = Phase.RESTARTING;
            pendingConfirmWord = null;
            // Drop any tasks left over from a previous (interrupted) sequence so the list
            // does not grow unbounded over many restarts on a long-lived server.
            for (BukkitTask task : pendingTasks) {
                task.cancel();
            }
            pendingTasks.clear();
            if ("manual".equals(reason)) {
                plugin.notifier().oneShot("manual-started", Map.of("reason", manualReason));
            }
            // Pre-commands console
            for (String command : config.preCommands) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
            }
            pendingTasks.add(Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (config.kickEnabled) {
                    Component kickMessage = plugin.messages().build("kick", Map.of());
                    for (Player player : Bukkit.getOnlinePlayers()) {
                        player.kick(kickMessage);
                    }
                    pendingTasks.add(Bukkit.getScheduler().runTaskLater(plugin,
                            this::executeRestartChain, config.chainDelayTicks));
                } else {
                    pendingTasks.add(Bukkit.getScheduler().runTaskLater(plugin,
                            this::executeRestartChain, config.chainDelayTicks));
                }
            }, config.preDelayTicks));
            return true;
        } finally {
            sequenceGuard = false;
        }
    }

    private void executeRestartChain() {
        Config config = plugin.config();
        CommandMap commandMap = Bukkit.getCommandMap();
        String found = null;
        for (String candidate : config.restartChain) {
            Command command = commandMap.getCommand(candidate);
            if (command == null && candidate.contains(":")) {
                command = commandMap.getCommand(candidate.substring(candidate.indexOf(':') + 1));
            }
            if (command != null) {
                found = candidate;
                break;
            }
        }
        if (found != null) {
            plugin.logger().info("[KLrestart] Executing restart command: " + found);
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), found);
            armRestartWatchdog();
            return;
        }
        if (config.finalShutdown) {
            plugin.logger().warning("[KLrestart] No restart command found, executing Bukkit.shutdown()");
            Bukkit.shutdown();
        } else {
            // Dead end: nothing was executed. Recover the schedule so the next slot
            // (or the pending manual context) does not get stuck in RESTARTING forever:
            // drop the slot that just failed to run, keep any still-future slot
            // untouched, and return to the counting loop.
            plugin.logger().severe("[KLrestart] No restart command found, shutdown disabled "
                    + "— restart not executed; recovering the schedule");
            plugin.notifier().oneShot("restart-failed", Map.of());
            long now = nowSec();
            if (plan == null || plan.epochSecond() <= now) {
                advancePlan(now);
            }
            phase = plan == null ? Phase.IDLE : Phase.COUNTING;
            plugin.logger().info("[KLrestart] Recovered: next slot "
                    + (plan == null ? "none (IDLE)" : plan.key()));
        }
    }

    /**
     * The restart command was dispatched; the server is expected to go down
     * shortly. If it is still running after the watchdog window
     * ({@code restart.watchdog-seconds}, 0 disables the watchdog), the chain
     * failed silently (the command errored, no restartmod, …) and — without
     * this recovery — the orchestrator would stay stuck in RESTARTING
     * forever. Mirrors the no-command dead-end recovery: report the failure,
     * drop the just-run slot, keep any still-future slot, return to counting.
     */
    private void armRestartWatchdog() {
        int seconds = plugin.config().watchdogSeconds;
        if (seconds <= 0) {
            return;
        }
        pendingTasks.add(Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (phase != Phase.RESTARTING) {
                return; // the sequence was reset (reload/disable) or finished
            }
            plugin.logger().severe("[KLrestart] The restart command did not bring the server "
                    + "down within " + seconds + "s — recovering the schedule");
            plugin.notifier().oneShot("restart-failed", Map.of());
            long now = nowSec();
            if (plan == null || plan.epochSecond() <= now) {
                advancePlan(now);
            }
            phase = plan == null ? Phase.IDLE : Phase.COUNTING;
            plugin.logger().info("[KLrestart] Recovered: next slot "
                    + (plan == null ? "none (IDLE)" : plan.key()));
        }, (long) seconds * 20L));
    }

    // ------------------------------------------------------------- commands

    /** /klrestart now (without confirm arg). true — waiting for confirmation word. */
    public boolean requestNow(String reasonLabel) {
        manualReason = reasonLabel;
        if (phase == Phase.RESTARTING) {
            plugin.notifier().oneShot("already-restarting", Map.of());
            return false;
        }
        Config config = plugin.config();
        if (!config.confirmEnabled) {
            startRestartSequence("manual");
            return false;
        }
        if (pendingConfirmWord == null) {
            pendingConfirmWord = config.confirmWord;
            pendingConfirmDeadlineSec = nowSec() + config.confirmTimeoutSec;
        }
        plugin.notifier().oneShot("confirm-prompt",
                Map.of("word", config.confirmWord, "seconds", String.valueOf(config.confirmTimeoutSec)));
        return true;
    }

    /**
     * Immediate restart without the confirmation flow (KLRestartApi.restartNow()).
     * A pending confirmation word is dropped: {@code /klrestart now} after an API
     * restart gets a fresh prompt instead of reviving the old one.
     *
     * @return true — the sequence was started; false — a restart is already in
     * progress or the pre-restart event cancelled it.
     */
    public boolean forceNow(String reasonLabel) {
        manualReason = reasonLabel;
        if (phase == Phase.RESTARTING) {
            plugin.notifier().oneShot("already-restarting", Map.of());
            return false;
        }
        pendingConfirmWord = null;
        return startRestartSequence("manual");
    }

    /** /klrestart now <word> */
    public boolean confirmNow(String word, String reasonLabel) {
        manualReason = reasonLabel;
        if (pendingConfirmWord == null) {
            plugin.notifier().oneShot("confirm-wrong", Map.of());
            return false;
        }
        if (nowSec() >= pendingConfirmDeadlineSec) {
            pendingConfirmWord = null;
            plugin.notifier().oneShot("confirm-expired", Map.of());
            return false;
        }
        if (!word.equalsIgnoreCase(pendingConfirmWord)) {
            plugin.notifier().oneShot("confirm-wrong", Map.of());
            return false;
        }
        pendingConfirmWord = null;
        plugin.notifier().oneShot("confirm-done", Map.of());
        return startRestartSequence("manual");
    }

    public boolean cancel() {
        if (plan == null) {
            plugin.notifier().oneShot("nothing-to-cancel", Map.of());
            return false;
        }
        if (phase == Phase.RESTARTING) {
            plugin.notifier().oneShot("already-restarting", Map.of());
            return false;
        }
        long now = nowSec();
        plugin.state().markCancelled(plan.key(), now);
        plugin.notifier().oneShot("cancelled", values(plan, now));
        fireCancelled("command");
        advancePlan(now);
        return true;
    }

    public boolean resume() {
        if (plugin.state().cancelled().isEmpty()) {
            plugin.notifier().oneShot("nothing-to-resume", Map.of());
            return false;
        }
        long now = nowSec();
        SlotPlanner.NextSlot preview = SlotPlanner.nextSlot(zdt(now), plugin.config().slots,
                plugin.config().zone, key -> plugin.state().skipped().containsKey(key));
        plugin.state().clearCancelled();
        plugin.notifier().oneShot(preview == null ? "resumed-none" : "resumed",
                preview == null ? Map.of() : values(preview, now));
        replan(now);
        return true;
    }

    public boolean skip() {
        if (plan == null) {
            plugin.notifier().oneShot("nothing-to-skip", Map.of());
            return false;
        }
        if (phase == Phase.RESTARTING) {
            plugin.notifier().oneShot("already-restarting", Map.of());
            return false;
        }
        long now = nowSec();
        plugin.state().markSkipped(plan.key(), now);
        plugin.notifier().oneShot("skipped-manual", values(plan, now));
        advancePlan(now);
        return true;
    }

    /** true — slot delayed, false — nothing to delay or limit exceeded. */
    public boolean delay(long seconds) {
        if (plan == null) {
            plugin.notifier().oneShot("nothing-to-delay", Map.of());
            return false;
        }
        if (phase == Phase.RESTARTING) {
            plugin.notifier().oneShot("already-restarting", Map.of());
            return false;
        }
        if (seconds > plugin.config().delayLimitSec) {
            plugin.notifier().oneShot("delay-too-long", Map.of("limit", Durations.formatShort(plugin.config().language, plugin.config().delayLimitSec)));
            return false;
        }
        long newEpoch = plan.epochSecond() + seconds;
        long now = nowSec();
        java.time.LocalDate newDate = zdt(newEpoch).toLocalDate();
        plan = new SlotPlanner.NextSlot(newEpoch, plan.slot(), newDate, plan.key());
        cursor.reset();
        // Keep planMidnightEpoch at the real calendar midnight (not the delayed time).
        // When the midnight tick fires, onTick() detects the plan is still in the
        // future and keeps it (advancing only the day marker), so the `remaining <= 0`
        // branch fires the delayed slot on time. If planMidnightEpoch were set to the
        // delayed time, the check would fire at the due instant and re-plan from "now",
        // discarding this non-schedule slot and silently skipping the restart.
        planMidnightEpoch = SlotPlanner.nextMidnightEpoch(zdt(now), plugin.config().zone);
        java.util.Map<String, String> values = new java.util.HashMap<>();
        values.putAll(values(plan, now));
        values.put("delay", Durations.formatShort(plugin.config().language, seconds));
        plugin.notifier().oneShot("delayed", values);
        return true;
    }

    public void testThreshold(long thresholdSec) {
        long now = nowSec();
        ZonedDateTime target = zdt(now + thresholdSec);
        plugin.notifier().warning(thresholdSec, thresholdSec, target, "test");
    }

    // ------------------------------------------------------------------ api

    public Phase phase() {
        return phase;
    }

    public Optional<ZonedDateTime> nextRestart() {
        if (plan == null) {
            return Optional.empty();
        }
        return Optional.of(zdt(plan.epochSecond()));
    }

    public long timeRemainingSec() {
        if (plan == null || phase == Phase.IDLE) {
            return 0;
        }
        return Math.max(0, plan.epochSecond() - nowSec());
    }

    public String stateLabelKey() {
        if (phase == Phase.RESTARTING) {
            return "states.restarting";
        }
        if (pendingConfirmWord != null) {
            return "states.pending-confirm";
        }
        if (plan == null) {
            return "states.no-schedule";
        }
        return phase == Phase.COUNTING ? "states.counting" : "states.idle";
    }

    /** Cleanup for reload/disable: cancel all pending tasks and reset fields. */
    public void reset() {
        for (BukkitTask task : pendingTasks) {
            task.cancel();
        }
        pendingTasks.clear();
        pendingConfirmWord = null;
        pendingConfirmDeadlineSec = 0;
        plan = null;
        cursor = null;
        lastNowSec = -1;
        phase = Phase.IDLE;
    }

    // --------------------------------------------------------------- helpers

    private Predicate<String> blocked() {
        return key -> plugin.state().cancelled().containsKey(key)
                || plugin.state().skipped().containsKey(key);
    }

    private void fireCancelled(String reason) {
        fireCancelled(reason, plan == null ? "manual" : plan.key());
    }

    private void fireCancelled(String reason, String slotKey) {
        Bukkit.getPluginManager().callEvent(new KLRestartCancelledEvent(slotKey, reason));
    }

    private ZonedDateTime zdt(long epochSecond) {
        return ZonedDateTime.ofInstant(Instant.ofEpochSecond(epochSecond), plugin.config().zone);
    }

    private long nowSec() {
        return System.currentTimeMillis() / 1000;
    }

    private java.util.Map<String, String> values(SlotPlanner.NextSlot slot, long nowSec) {
        ZonedDateTime target = zdt(slot.epochSecond());
        java.util.Map<String, String> values = new java.util.HashMap<>();
        values.put("time", target.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")));
        values.put("date", target.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM")));
        long remaining = Math.max(0, slot.epochSecond() - nowSec);
        values.put("remaining", Durations.formatRemaining(plugin.config().language, remaining));
        values.put("seconds", String.valueOf(remaining));
        values.put("reason", "");
        values.put("zone", plugin.config().zone.getId());
        values.put("state", plugin.messages().get(stateLabelKey()));
        return values;
    }
}
