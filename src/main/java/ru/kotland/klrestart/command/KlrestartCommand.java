package ru.kotland.klrestart.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import ru.kotland.klrestart.KLrestartPlugin;
import ru.kotland.klrestart.restart.Orchestrator;
import ru.kotland.klrestart.schedule.Slot;
import ru.kotland.klrestart.util.Durations;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * /klrestart (alias /klr): status / now / cancel / resume / skip / delay /
 * schedule / reload / test / help. All schedule edits are persisted to
 * config.yml with comments preserved, then the plugin is reloaded.
 */
public final class KlrestartCommand implements CommandExecutor, TabCompleter {

    /** Strict HH:mm (24h): 00:00 .. 23:59. */
    private static final Pattern HHMM = Pattern.compile("([01]\\d|2[0-3]):([0-5]\\d)");

    private final KLrestartPlugin plugin;

    public KlrestartCommand(KLrestartPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("klrestart.status")) {
            sendDenied(sender, "klrestart.status");
            return true;
        }
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "status" -> sendStatus(sender);
            case "now" -> handleNow(sender, args);
            case "cancel" -> handleAction(sender, "klrestart.cancel", plugin.orchestrator()::cancel);
            case "resume" -> handleAction(sender, "klrestart.cancel", plugin.orchestrator()::resume);
            case "skip" -> handleAction(sender, "klrestart.cancel", plugin.orchestrator()::skip);
            case "delay" -> handleDelay(sender, args);
            case "schedule" -> handleSchedule(sender, args);
            case "reload" -> handleReload(sender);
            case "test" -> handleTest(sender, args);
            case "help" -> sendHelp(sender);
            default -> send(sender, "unknown-sub", Map.of());
        }
        return true;
    }

    // ------------------------------------------------------------- status

    private void sendStatus(CommandSender sender) {
        if (plugin.orchestrator().nextRestart().isEmpty()) {
            send(sender, "status-none", Map.of("state", plugin.messages().get(plugin.orchestrator().stateLabelKey())));
        } else {
            var zdt = plugin.orchestrator().nextRestart().get();
            send(sender, "status-line", Map.of(
                    "time", zdt.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")),
                    "date", zdt.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM")),
                    "remaining", Durations.formatRemaining(plugin.config().language, plugin.orchestrator().timeRemainingSec()),
                    "zone", plugin.config().zone.getId(),
                    "state", plugin.messages().get(plugin.orchestrator().stateLabelKey())));
        }
    }

    // ---------------------------------------------------------------- now

    private void handleNow(CommandSender sender, String[] args) {
        if (!sender.hasPermission("klrestart.now")) {
            sendDenied(sender, "klrestart.now");
            return;
        }
        String reason = sender.getName();
        if (args.length > 1) {
            plugin.orchestrator().confirmNow(args[1], reason);
        } else {
            plugin.orchestrator().requestNow(reason);
        }
    }

    // ------------------------------------------------- cancel / resume / skip

    private void handleAction(CommandSender sender, String perm, Supplier<Boolean> action) {
        if (!sender.hasPermission(perm)) {
            sendDenied(sender, perm);
            return;
        }
        // The orchestrator sends its own messages (done / nothing to do).
        action.get();
    }

    // --------------------------------------------------------------- delay

    private void handleDelay(CommandSender sender, String[] args) {
        if (!sender.hasPermission("klrestart.delay")) {
            sendDenied(sender, "klrestart.delay");
            return;
        }
        if (args.length < 2) {
            send(sender, "need-arg", Map.of("usage", plugin.messages().get("usage.delay")));
            return;
        }
        long sec = Durations.parseSeconds(args[1]);
        if (sec <= 0) {
            send(sender, "delay-invalid", Map.of("input", args[1]));
            return;
        }
        if (sec > plugin.config().delayLimitSec) {
            send(sender, "delay-too-long", Map.of("limit", Durations.formatShort(plugin.config().language, plugin.config().delayLimitSec)));
            return;
        }
        // delay() returns false when there is nothing to delay — in that case the
        // orchestrator has already sent "nothing-to-delay"; do not double-send.
        if (!plugin.orchestrator().delay(sec)) {
            return;
        }
        send(sender, "delayed-ok", Map.of(
                "delay", Durations.formatShort(plugin.config().language, sec),
                "time", plugin.orchestrator().nextRestart()
                        .map(z -> z.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")))
                        .orElse("—")));
    }

    // ------------------------------------------------------------- schedule

    private void handleSchedule(CommandSender sender, String[] args) {
        if (!sender.hasPermission("klrestart.schedule")) {
            sendDenied(sender, "klrestart.schedule");
            return;
        }
        String action = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "list";
        switch (action) {
            case "list" -> scheduleList(sender);
            case "add" -> scheduleAdd(sender, args);
            case "remove" -> scheduleRemove(sender, args);
            case "toggle" -> scheduleToggle(sender, args);
            default -> send(sender, "unknown-sub", Map.of());
        }
    }

    private void scheduleList(CommandSender sender) {
        List<Slot> slots = plugin.config().slots;
        if (slots.isEmpty()) {
            send(sender, "empty-schedule", Map.of());
            return;
        }
        send(sender, "slot-list", Map.of("count", String.valueOf(slots.size())));
        for (Slot s : slots) {
            String state = s.enabled() ? plugin.messages().get("state-enabled")
                    : plugin.messages().get("state-disabled");
            String days = s.weekdays().isEmpty()
                    ? plugin.messages().get("days-all")
                    : s.weekdays().stream().map(Slot::dayName).sorted().collect(Collectors.joining(", "));
            send(sender, "slot-line", Map.of("time", s.label(), "state", state, "days", days));
        }
    }

    private void scheduleAdd(CommandSender sender, String[] args) {
        String timeRaw = args.length >= 3 ? args[2].trim() : null;
        if (timeRaw == null) {
            send(sender, "need-arg", Map.of("usage", plugin.messages().get("usage.schedule")));
            return;
        }
        LocalTime time = parseHHmm(timeRaw);
        if (time == null) {
            send(sender, "slot-invalid-time", Map.of("time", timeRaw));
            return;
        }
        String label = String.format("%02d:%02d", time.getHour(), time.getMinute());
        List<Slot> slots = new ArrayList<>(plugin.config().slots);
        if (findSlotIndex(slots, label) >= 0) {
            send(sender, "slot-exists", Map.of("time", label));
            return;
        }
        slots.add(new Slot(label, time, Set.of(), true, List.of()));
        if (saveAndReload(sender, slots)) {
            send(sender, "slot-added", Map.of("time", label));
        }
    }

    private void scheduleRemove(CommandSender sender, String[] args) {
        String timeRaw = args.length >= 3 ? args[2].trim() : null;
        if (timeRaw == null) {
            send(sender, "need-arg", Map.of("usage", plugin.messages().get("usage.schedule")));
            return;
        }
        String label = normalizeHHmm(timeRaw);
        if (label == null) {
            send(sender, "slot-invalid-time", Map.of("time", timeRaw));
            return;
        }
        List<Slot> slots = new ArrayList<>(plugin.config().slots);
        int idx = findSlotIndex(slots, label);
        if (idx < 0) {
            send(sender, "slot-missing", Map.of("time", label));
            return;
        }
        slots.remove(idx);
        if (saveAndReload(sender, slots)) {
            send(sender, "slot-removed", Map.of("time", label));
        }
    }

    private void scheduleToggle(CommandSender sender, String[] args) {
        String timeRaw = args.length >= 3 ? args[2].trim() : null;
        if (timeRaw == null) {
            send(sender, "need-arg", Map.of("usage", plugin.messages().get("usage.schedule")));
            return;
        }
        String label = normalizeHHmm(timeRaw);
        if (label == null) {
            send(sender, "slot-invalid-time", Map.of("time", timeRaw));
            return;
        }
        List<Slot> slots = new ArrayList<>(plugin.config().slots);
        int idx = findSlotIndex(slots, label);
        if (idx < 0) {
            send(sender, "slot-missing", Map.of("time", label));
            return;
        }
        Slot old = slots.get(idx);
        boolean newEnabled = !old.enabled();
        slots.set(idx, new Slot(old.label(), old.time(), old.weekdays(), newEnabled, old.thresholds()));
        if (saveAndReload(sender, slots)) {
            String state = newEnabled ? plugin.messages().get("state-enabled")
                    : plugin.messages().get("state-disabled");
            send(sender, "slot-toggled", Map.of("time", label, "state", state));
        }
    }

    /**
     * Persist the new slot list to config.yml (comments preserved) and reload.
     * During RESTARTING the reload would be refused anyway, so the file is
     * not written at all: reply with the busy notice and return false,
     * letting the caller skip the success message.
     */
    private boolean saveAndReload(CommandSender sender, List<Slot> newSlots) {
        if (plugin.orchestrator() != null
                && plugin.orchestrator().phase() == Orchestrator.Phase.RESTARTING) {
            send(sender, "reload-busy", Map.of());
            return false;
        }
        plugin.config().saveSchedule(newSlots, plugin.logger());
        return plugin.reload();
    }

    /** Strict HH:mm parse (00:00 .. 23:59) or null. */
    private static LocalTime parseHHmm(String raw) {
        Matcher m = HHMM.matcher(raw);
        if (!m.matches()) {
            return null;
        }
        return LocalTime.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)));
    }

    /** Normalize a valid HH:mm to "HH:mm"; null if invalid. */
    private static String normalizeHHmm(String raw) {
        LocalTime t = parseHHmm(raw);
        return t == null ? null : String.format("%02d:%02d", t.getHour(), t.getMinute());
    }

    /** Index of the slot with the given "HH:mm" label, or -1. */
    private static int findSlotIndex(List<Slot> slots, String label) {
        for (int i = 0; i < slots.size(); i++) {
            if (label.equals(slots.get(i).label())) {
                return i;
            }
        }
        return -1;
    }

    // -------------------------------------------------------------- reload

    private void handleReload(CommandSender sender) {
        if (!sender.hasPermission("klrestart.reload")) {
            sendDenied(sender, "klrestart.reload");
            return;
        }
        if (plugin.reload()) {
            send(sender, "config-reloaded", Map.of());
        } else {
            send(sender, "reload-busy", Map.of());
        }
    }

    // ---------------------------------------------------------------- test

    private void handleTest(CommandSender sender, String[] args) {
        if (!sender.hasPermission("klrestart.admin")) {
            sendDenied(sender, "klrestart.admin");
            return;
        }
        if (args.length < 2) {
            send(sender, "need-arg", Map.of("usage", plugin.messages().get("usage.test")));
            return;
        }
        long sec = Durations.parseSeconds(args[1]);
        if (sec <= 0) {
            send(sender, "need-arg", Map.of("usage", plugin.messages().get("usage.test")));
            return;
        }
        plugin.orchestrator().testThreshold(sec);
        send(sender, "test-sent", Map.of("threshold", args[1]));
    }

    // ---------------------------------------------------------------- help

    private void sendHelp(CommandSender sender) {
        send(sender, "help", Map.of());
    }

    // ----------------------------------------------------------- helpers

    private void send(CommandSender sender, String key, Map<String, String> values) {
        sender.sendMessage(plugin.messages().build(key, values));
    }

    private void sendDenied(CommandSender sender, String node) {
        send(sender, "denied", Map.of("node", node));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("klrestart.status")) {
            return List.of();
        }
        String prefix = args.length > 0 ? args[args.length - 1].toLowerCase(Locale.ROOT) : "";
        if (args.length == 1) {
            return complete(List.of("status", "now", "cancel", "resume", "skip", "delay",
                    "schedule", "reload", "test", "help"), prefix);
        }
        if (args.length == 2 && "schedule".equalsIgnoreCase(args[0])) {
            return complete(List.of("list", "add", "remove", "toggle"), prefix);
        }
        if (args.length == 3 && "schedule".equalsIgnoreCase(args[0])) {
            String action = args[1].toLowerCase(Locale.ROOT);
            if (action.equals("remove") || action.equals("toggle")) {
                List<String> times = plugin.config().slots.stream().map(Slot::label).toList();
                return complete(times, prefix);
            }
            if (action.equals("add")) {
                // Don't suggest already-existing slots when adding a new one.
                return List.of();
            }
            return List.of();
        }
        if (args.length == 2 && ("delay".equalsIgnoreCase(args[0]) || "test".equalsIgnoreCase(args[0]))) {
            return complete(List.of("30m", "15m", "10m", "5m", "1m", "30s", "10s", "5s"), prefix);
        }
        return List.of();
    }

    private static List<String> complete(List<String> candidates, String prefix) {
        List<String> out = new ArrayList<>();
        for (String c : candidates) {
            if (c.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                out.add(c);
            }
        }
        return out;
    }
}
