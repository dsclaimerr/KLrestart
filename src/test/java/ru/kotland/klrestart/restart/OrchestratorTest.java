package ru.kotland.klrestart.restart;

import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import ru.kotland.klrestart.KLrestartPlugin;
import ru.kotland.klrestart.config.Config;
import ru.kotland.klrestart.config.Messages;
import ru.kotland.klrestart.config.StateStore;
import ru.kotland.klrestart.notification.Notifier;
import ru.kotland.klrestart.schedule.Slot;
import ru.kotland.klrestart.schedule.SlotPlanner;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Orchestrator integration tests using MockBukkit.
 * Covers: no catch-up on boot (missed slots are ignored), midnight crossover, clock rewind,
 * one-shot fire, cancel/skip/delay/limit, empty schedule, config migration, state cleanup.
 */
class OrchestratorTest {

    private static final ZoneId MOW = ZoneId.of("Europe/Moscow");

    private ServerMock serverMock;
    private Config testConfig;
    private StateStore testState;
    private Orchestrator orchestrator;
    private KLrestartPlugin mockPlugin;
    private Notifier mockNotifier;
    private Messages mockMessages;
    private Logger testLogger;
    private Logger mockLogger;
    @TempDir
    private Path tempDir;

    @BeforeEach
    void setup() throws Exception {
        // Initialize MockBukkit
        serverMock = MockBukkit.mock();

        testLogger = Logger.getLogger("test");

        // Build a minimal Config-like object using reflection on Config.load
        File configFile = tempDir.resolve("config.yml").toFile();
        File stateFile = tempDir.resolve("state.yml").toFile();
        File messagesFile = tempDir.resolve("messages.yml").toFile();

        // Create a valid config.yml matching actual format
        String configContent = """
            config-version: 1
            language: en
            time-zone: Europe/Moscow
            schedule:
              - time: "03:00"
                enabled: true
              - time: "12:00"
                enabled: true
            thresholds:
              - 30m
              - 15m
              - 10m
              - 5m
              - 1m
              - 30s
              - 10s
              - 5s
              - 4s
              - 3s
              - 2s
              - 1s
            notifications:
              chat:
                enabled: true
              title:
                enabled: true
                fade-in: 5
                stay: 20
                fade-out: 10
            restart:
              pre-commands:
                - save-all
              pre-delay-ticks: 20
              kick:
                enabled: false
              chain:
                - restart
                - spigot:restart
              final-shutdown: true
              chain-delay-ticks: 40
              skip-when-empty: false
            confirm:
              enabled: true
              word: confirm
              timeout-seconds: 30
            delay-limit: 2h
            debug: false
            """;

        java.nio.file.Files.writeString(configFile.toPath(), configContent);

        // Create messages.yml
        String messagesContent = """
            prefix: "<gradient:#FFB74D:#FF5722>⚡</gradient> <bold><#FF7043>KLrestart</bold> <white>» "
            final: "<yellow>Restart in <bold><white>%seconds%</white></bold> s!"
            title-final-main: "<white><huge><bold>%seconds%</bold></huge>"
            title-final-sub: "<gray>scheduled restart"
            warning: "Scheduled restart in <bold><white>%remaining%</white></bold> (%time%)."
            title-main: "<white>Scheduled restart</white>"
            title-sub: "<gray>in %remaining% (%time%)"
            cancelled: "Scheduled restart (%time%, %date%) has been cancelled."
            resumed: "Scheduled restart (%time%, %date%) is back on schedule."
            resumed-none: "Cancelled slots restored, but schedule has no future slots."
            skipped: "Restart (%time%, %date%) was skipped — the server started after its time."
            skipped-manual: "Slot (%time%, %date%) was skipped by command."
            delayed: "Scheduled restart delayed by %delay%, now: %time% (%date%)."
            manual-started: "Restart started manually <gray>(%reason%)</gray>."
            confirm-prompt: "Confirm: <bold><white>/klrestart now %word%</white></bold> <gray>(within %seconds% s)</gray>."
            confirm-done: "Confirmed — restart is starting."
            confirm-expired: "Confirmation expired, no restart was started."
            confirm-wrong: "Wrong confirmation word."
            config-reloaded: "KLrestart configuration reloaded."
            empty-schedule: "Schedule is empty. Add a slot: <white>/klrestart schedule add HH:mm</white>."
            already-restarting: "A restart is already in progress — wait for it to finish."
            nothing-to-cancel: "Nothing to cancel: there are no upcoming slots."
            nothing-to-resume: "There are no cancelled slots."
            nothing-to-skip: "Nothing to skip: there are no upcoming slots."
            nothing-to-delay: "Nothing to delay: there are no upcoming slots."
            status-line: "Next: <bold><white>%time%</white></bold> <gray>(%date%)</gray>, in <white>%remaining%</white>. Time zone: <white>%zone%</white>. State: <white>%state%</white>."
            status-none: "No scheduled restarts <gray>(empty or cancelled)</gray>. State: <white>%state%</white>."
            kick: "The server is restarting. Come back in a minute!"
            denied: "<red>Insufficient permission <gray>(%node%)</gray>."
            unknown-sub: "Unknown subcommand. List: <white>/klrestart help</white>."
            need-arg: "Argument required: <white>%usage%</white>."
            usage:
              delay: "Delay the next slot: <white>/klrestart delay 10m</white>"
              schedule: "Schedule: <white>/klrestart schedule list|add HH:mm|remove HH:mm|toggle HH:mm</white>"
              test: "Preview a notification: <white>/klrestart test 5m</white>"
            help: |
              <white>Commands:</white>
              <dark_gray> - status</dark_gray> — next slot, remaining time, state
              <dark_gray> - now</dark_gray> — restart now <gray>(word confirmation)</gray>
              <dark_gray> - cancel / resume / skip</dark_gray> — cancel, restore, skip slot
              <dark_gray> - delay 10m</dark_gray> — delay the next slot <gray>(limit in config)</gray>
              <dark_gray> - schedule list|add|remove|toggle</dark_gray> — edit the schedule
              <dark_gray> - reload</dark_gray> — reload configuration
              <dark_gray> - test 5m</dark_gray> — preview a notification
              <dark_gray> - help</dark_gray> — this list
            slot-added: "Slot %time% added to the schedule."
            slot-removed: "Slot %time% removed from the schedule."
            slot-toggled: "Slot %time% is now <white>%state%</white>."
            slot-exists: "Slot %time% already exists."
            slot-missing: "Slot %time% is not in the schedule."
            slot-invalid-time: "<red>Invalid time (HH:mm expected): </red><white>%time%</white>"
            slot-list: "Schedule — <white>%count%</white> slot(s):"
            slot-line: " • <white>%time%</white> <gray>(%state%, %days%)</gray>"
            state-enabled: "enabled"
            state-disabled: "disabled"
            days-all: "all days"
            delay-too-long: "<red>Delay limit is %limit%. </red>"
            delayed-ok: "Next slot delayed by %delay% <gray>(now %time%)</gray>."
            test-sent: "Preview of threshold %threshold% sent."
            states:
              idle: "waiting"
              counting: "countdown"
              pending-confirm: "awaiting confirmation"
              restarting: "restarting"
              no-schedule: "no schedule"
            """;
        java.nio.file.Files.writeString(messagesFile.toPath(), messagesContent);

        testConfig = Config.load(configFile, testLogger);
        testState = StateStore.load(stateFile, testLogger);
        mockMessages = Messages.load(messagesFile, testLogger);
        mockNotifier = mock(Notifier.class);
        mockPlugin = mock(KLrestartPlugin.class);

        when(mockPlugin.config()).thenReturn(testConfig);
        when(mockPlugin.state()).thenReturn(testState);
        when(mockPlugin.messages()).thenReturn(mockMessages);
        when(mockPlugin.notifier()).thenReturn(mockNotifier);
        when(mockPlugin.logger()).thenReturn(testLogger);
        when(mockPlugin.getServer()).thenReturn(serverMock);
        when(mockPlugin.isEnabled()).thenReturn(true);

        orchestrator = new Orchestrator(mockPlugin);
    }

    private void setupWithLogger(Logger logger) {
        when(mockPlugin.logger()).thenReturn(logger);
    }

    @AfterEach
    void teardown() {
        MockBukkit.unmock();
    }

    // Helper to call private init method
    private void initOrchestrator(long nowSec) throws Exception {
        Method initMethod = Orchestrator.class.getDeclaredMethod("init", long.class);
        initMethod.setAccessible(true);
        initMethod.invoke(orchestrator, nowSec);
    }

    // Helper to call onTick
    private void onTick(long nowSec) throws Exception {
        Method onTickMethod = Orchestrator.class.getDeclaredMethod("onTick", long.class);
        onTickMethod.setAccessible(true);
        onTickMethod.invoke(orchestrator, nowSec);
    }

    // Helper to get phase via reflection
    private Orchestrator.Phase getPhase() throws Exception {
        Field phaseField = Orchestrator.class.getDeclaredField("phase");
        phaseField.setAccessible(true);
        return (Orchestrator.Phase) phaseField.get(orchestrator);
    }

    // Helper to get plan via reflection
    private SlotPlanner.NextSlot getPlan() throws Exception {
        Field planField = Orchestrator.class.getDeclaredField("plan");
        planField.setAccessible(true);
        return (SlotPlanner.NextSlot) planField.get(orchestrator);
    }

    // Helper to call delay
    private boolean callDelay(long seconds) throws Exception {
        Method delayMethod = Orchestrator.class.getDeclaredMethod("delay", long.class);
        delayMethod.setAccessible(true);
        return (boolean) delayMethod.invoke(orchestrator, seconds);
    }

    // Helper to call cancel
    private boolean callCancel() throws Exception {
        Method cancelMethod = Orchestrator.class.getDeclaredMethod("cancel");
        cancelMethod.setAccessible(true);
        return (boolean) cancelMethod.invoke(orchestrator);
    }

    // Helper to call skip
    private boolean callSkip() throws Exception {
        Method skipMethod = Orchestrator.class.getDeclaredMethod("skip");
        skipMethod.setAccessible(true);
        return (boolean) skipMethod.invoke(orchestrator);
    }

    // Helper to call requestNow
    private boolean callRequestNow(String reason) throws Exception {
        Method requestNowMethod = Orchestrator.class.getDeclaredMethod("requestNow", String.class);
        requestNowMethod.setAccessible(true);
        return (boolean) requestNowMethod.invoke(orchestrator, reason);
    }

    // Helper to call confirmNow
    private boolean callConfirmNow(String word, String reason) throws Exception {
        Method confirmNowMethod = Orchestrator.class.getDeclaredMethod("confirmNow", String.class, String.class);
        confirmNowMethod.setAccessible(true);
        return (boolean) confirmNowMethod.invoke(orchestrator, word, reason);
    }

    // ----------------------------------------------------------------------
    // Boot / catch-up regression: init() (enable or /klr reload) must never
    // start a restart for slots that passed while the server was down.
    // ----------------------------------------------------------------------

    @Test
    void initAfterMissedSlotDoesNotRestartAndPlansNextFuture() throws Exception {
        // Server boots at 03:00:40, 40 s after the 03:00 slot: no late restart,
        // no "skipped" mark, no notification — the plan points at the next future slot.
        ZonedDateTime start = ZonedDateTime.of(2026, 12, 9, 3, 0, 40, 0, MOW);
        initOrchestrator(start.toEpochSecond());

        assertEquals(Orchestrator.Phase.COUNTING, getPhase());
        SlotPlanner.NextSlot plan = getPlan();
        assertEquals("12:00", plan.slot().label());
        assertEquals(LocalDate.of(2026, 12, 9), plan.slotDate());
        verifyNoInteractions(mockNotifier);
        assertTrue(testState.skipped().isEmpty(), "missed slot must not be marked skipped");
        assertTrue(testState.cancelled().isEmpty());
    }

    @Test
    void repeatedInitDoesNotRestart() throws Exception {
        // Repeated boots (or /klr reload) minutes past the 03:00 slot: every init()
        // only re-plans the next future slot and never starts a restart.
        ZonedDateTime first = ZonedDateTime.of(2026, 12, 9, 3, 4, 0, 0, MOW);
        ZonedDateTime second = ZonedDateTime.of(2026, 12, 9, 3, 4, 30, 0, MOW);
        initOrchestrator(first.toEpochSecond());
        initOrchestrator(second.toEpochSecond());

        assertEquals(Orchestrator.Phase.COUNTING, getPhase());
        assertEquals("12:00", getPlan().slot().label());
        verifyNoInteractions(mockNotifier);
        assertTrue(testState.skipped().isEmpty());
    }

    @Test
    void scheduledSlotAtEpochFiresExactlyOnce() throws Exception {
        ZonedDateTime start = ZonedDateTime.of(2026, 12, 9, 2, 59, 55, 0, MOW);
        initOrchestrator(start.toEpochSecond());
        assertEquals("03:00", getPlan().slot().label());

        long slotEpoch = ZonedDateTime.of(2026, 12, 9, 3, 0, 0, 0, MOW).toEpochSecond();
        onTick(slotEpoch); // tick exactly at the slot's epoch
        assertEquals(Orchestrator.Phase.RESTARTING, getPhase());

        // Later ticks must not fire a second time or re-plan the slot.
        onTick(slotEpoch + 5);
        onTick(slotEpoch + 30);
        assertEquals(Orchestrator.Phase.RESTARTING, getPhase());
        assertEquals("03:00", getPlan().slot().label());
        verify(mockNotifier, never()).oneShot(eq("skipped"), any(Map.class));
    }

    @Test
    void requestNowDoesNotConsumeFutureSlot() throws Exception {
        // /klr now must not mark, cancel or skip the scheduled 12:00 slot: after the
        // manual restart the plan still points at it and no state entry appears.
        ZonedDateTime start = ZonedDateTime.of(2026, 12, 9, 10, 0, 0, 0, MOW);
        initOrchestrator(start.toEpochSecond());
        assertEquals("12:00", getPlan().slot().label());

        assertTrue(callRequestNow("player:test"));
        assertTrue(callConfirmNow("confirm", "player:test"));
        assertEquals(Orchestrator.Phase.RESTARTING, getPhase());

        assertEquals("12:00", getPlan().slot().label(), "manual restart must not consume the scheduled slot");
        assertTrue(testState.skipped().isEmpty());
        assertTrue(testState.cancelled().isEmpty());
        verify(mockNotifier, never()).oneShot(eq("skipped"), any(Map.class));
        verify(mockNotifier, never()).oneShot(eq("cancelled"), any(Map.class));
    }

    @Test
    void midnightCrossover() throws Exception {
        // Start at 23:30, next slot 03:00 next day
        ZonedDateTime start = ZonedDateTime.of(2026, 12, 9, 23, 30, 0, 0, MOW);
        long nowSec = start.toEpochSecond();

        initOrchestrator(nowSec);

        SlotPlanner.NextSlot plan = getPlan();
        assertNotNull(plan);
        assertEquals(LocalDate.of(2026, 12, 10), plan.slotDate());
        assertEquals("03:00", plan.slot().label());

        // Tick past midnight
        ZonedDateTime pastMidnight = ZonedDateTime.of(2026, 12, 10, 0, 30, 0, 0, MOW);
        onTick(pastMidnight.toEpochSecond());

        // Should replan and still find 03:00 same day
        SlotPlanner.NextSlot newPlan = getPlan();
        assertNotNull(newPlan);
        assertEquals(LocalDate.of(2026, 12, 10), newPlan.slotDate());
    }

    @Test
    void systemClockBackwardJumpReplans() throws Exception {
        ZonedDateTime start = ZonedDateTime.of(2026, 12, 9, 10, 0, 0, 0, MOW);
        long nowSec = start.toEpochSecond();

        // Use a mocked logger so we can verify the warning
        Logger log = mock(Logger.class);
        setupWithLogger(log);

        initOrchestrator(nowSec);
        onTick(nowSec);

        // Simulate clock jump backward by 10 seconds
        long past = nowSec - 10;
        onTick(past);

        // Should have logged warning and replanned
        verify(log).warning(contains("system time rollback"));
    }

    @Test
    void oneShotSlotFire() throws Exception {
        // Start just before slot
        ZonedDateTime start = ZonedDateTime.of(2026, 12, 9, 2, 59, 55, 0, MOW);
        long nowSec = start.toEpochSecond();

        initOrchestrator(nowSec);

        // Tick to exactly slot time
        onTick(nowSec + 5); // 03:00:00

        // Should start restarting
        assertEquals(Orchestrator.Phase.RESTARTING, getPhase());
    }

    @Test
    void cancelClearsPending() throws Exception {
        ZonedDateTime start = ZonedDateTime.of(2026, 12, 9, 10, 0, 0, 0, MOW);
        initOrchestrator(start.toEpochSecond());

        // First cancel - cancels 12:00 slot, advances to next day's 03:00
        assertTrue(callCancel());
        verify(mockNotifier).oneShot(eq("cancelled"), any(Map.class));

        // Second cancel - cancels next day's 03:00, advances to next day's 12:00
        assertTrue(callCancel());
        verify(mockNotifier, times(2)).oneShot(eq("cancelled"), any(Map.class));

        // Third cancel - cancels next day's 12:00, advances to following day's 03:00
        assertTrue(callCancel());
        verify(mockNotifier, times(3)).oneShot(eq("cancelled"), any(Map.class));
    }

    @Test
    void skipMarksSkipped() throws Exception {
        ZonedDateTime start = ZonedDateTime.of(2026, 12, 9, 10, 0, 0, 0, MOW);
        initOrchestrator(start.toEpochSecond());

        // First skip - skips 12:00 slot, advances to next day's 03:00
        assertTrue(callSkip());
        verify(mockNotifier).oneShot(eq("skipped-manual"), any(Map.class));

        // Second skip - skips next day's 03:00, advances to next day's 12:00
        assertTrue(callSkip());
        verify(mockNotifier, times(2)).oneShot(eq("skipped-manual"), any(Map.class));
    }

    @Test
    void delayWithinLimit() throws Exception {
        ZonedDateTime start = ZonedDateTime.of(2026, 12, 9, 10, 0, 0, 0, MOW);
        initOrchestrator(start.toEpochSecond());

        // Delay by 10 minutes (600 sec)
        assertTrue(callDelay(600));
        verify(mockNotifier).oneShot(eq("delayed"), any(Map.class));

        // Plan should be updated
        SlotPlanner.NextSlot plan = getPlan();
        assertNotNull(plan);
    }

    @Test
    void delayExceedsLimitRejected() throws Exception {
        ZonedDateTime start = ZonedDateTime.of(2026, 12, 9, 10, 0, 0, 0, MOW);
        initOrchestrator(start.toEpochSecond());

        // Delay limit is 7200 sec (2h), try 3 hours
        assertFalse(callDelay(10800));
        verify(mockNotifier).oneShot(eq("delay-too-long"), any(Map.class));
        // Verify plan was not modified (should still be 12:00 today)
        SlotPlanner.NextSlot plan = getPlan();
        assertNotNull(plan);
        assertEquals("12:00", plan.slot().label());
    }

    @Test
    void delayAtLimitAccepted() throws Exception {
        ZonedDateTime start = ZonedDateTime.of(2026, 12, 9, 10, 0, 0, 0, MOW);
        initOrchestrator(start.toEpochSecond());

        // Delay limit is 7200 sec (2h), try exactly 2 hours
        assertTrue(callDelay(7200));
        verify(mockNotifier).oneShot(eq("delayed"), any(Map.class));
    }

    @Test
    void delayAcrossMidnightStillFires() throws Exception {
        // Regression: a delay that pushes the slot past midnight must NOT silently drop it.
        // Use a late slot (23:50) so a 30-min delay lands at 00:20 next day.
        Field slotsField = Config.class.getDeclaredField("slots");
        slotsField.setAccessible(true);
        slotsField.set(testConfig, List.of(new Slot("23:50", LocalTime.of(23, 50), Set.of(), true, List.of())));
        Field limitField = Config.class.getDeclaredField("delayLimitSec");
        limitField.setAccessible(true);
        limitField.set(testConfig, 1800L);

        ZonedDateTime start = ZonedDateTime.of(2026, 12, 9, 23, 40, 0, 0, MOW);
        initOrchestrator(start.toEpochSecond());
        assertEquals("23:50", getPlan().slot().label());

        // Delay 30 min -> 00:20 next day (crosses midnight)
        assertTrue(callDelay(1800));
        SlotPlanner.NextSlot delayed = getPlan();
        assertEquals(LocalDate.of(2026, 12, 10), delayed.slotDate());

        // Tick at midnight: replan must keep the still-future delayed slot.
        onTick(ZonedDateTime.of(2026, 12, 10, 0, 0, 0, 0, MOW).toEpochSecond());
        SlotPlanner.NextSlot afterMidnight = getPlan();
        assertEquals(LocalDate.of(2026, 12, 10), afterMidnight.slotDate());
        assertEquals("23:50", afterMidnight.slot().label());

        // Tick just after the delayed slot time: restart must fire (not be skipped).
        onTick(ZonedDateTime.of(2026, 12, 10, 0, 20, 1, 0, MOW).toEpochSecond());
        assertEquals(Orchestrator.Phase.RESTARTING, getPhase());
    }

    @Test
    void emptySchedule() throws Exception {
        // Config with empty schedule
        File configFile = tempDir.resolve("config.yml").toFile();
        File stateFile = tempDir.resolve("state.yml").toFile();

        String emptyConfigContent = """
            config-version: 1
            language: en
            time-zone: Europe/Moscow
            schedule: []
            thresholds:
              - 30m
              - 15m
              - 10m
              - 5m
              - 1m
              - 30s
              - 10s
              - 5s
              - 4s
              - 3s
              - 2s
              - 1s
            notifications:
              chat:
                enabled: true
              title:
                enabled: true
                fade-in: 5
                stay: 20
                fade-out: 10
            restart:
              pre-commands:
                - save-all
              pre-delay-ticks: 20
              kick:
                enabled: false
              chain:
                - restart
                - spigot:restart
              final-shutdown: true
              chain-delay-ticks: 40
              skip-when-empty: false
            confirm:
              enabled: true
              word: confirm
              timeout-seconds: 30
            delay-limit: 2h
            debug: false
            """;
        java.nio.file.Files.writeString(configFile.toPath(), emptyConfigContent);

        Config emptyConfig = Config.load(configFile, testLogger);
        StateStore emptyState = StateStore.load(stateFile, testLogger);

        when(mockPlugin.config()).thenReturn(emptyConfig);
        when(mockPlugin.state()).thenReturn(emptyState);

        Orchestrator emptyOrch = new Orchestrator(mockPlugin);

        ZonedDateTime start = ZonedDateTime.of(2026, 12, 9, 10, 0, 0, 0, MOW);
        Method initMethod = Orchestrator.class.getDeclaredMethod("init", long.class);
        initMethod.setAccessible(true);
        initMethod.invoke(emptyOrch, start.toEpochSecond());

        Field phaseField = Orchestrator.class.getDeclaredField("phase");
        phaseField.setAccessible(true);
        assertEquals(Orchestrator.Phase.IDLE, phaseField.get(emptyOrch));
    }

    @Test
    void configMigration() throws Exception {
        // Old config without config-version should get defaults
        File configFile = tempDir.resolve("config.yml").toFile();
        String oldConfig = """
            time-zone: Europe/Moscow
            schedule:
              - time: "03:00"
                enabled: true
            """;
        java.nio.file.Files.writeString(configFile.toPath(), oldConfig);

        Config migratedConfig = Config.load(configFile, testLogger);
        assertEquals(2, migratedConfig.configVersion);
        assertEquals("Europe/Moscow", migratedConfig.zone.getId());
        assertFalse(migratedConfig.slots.isEmpty());
    }

    @Test
    void stateCleanupOnLoad() throws Exception {
        File stateFile = tempDir.resolve("state.yml").toFile();

        // Pre-populate with old entries (older than 2 days)
        String oldState = """
            cancelled:
              "2020-01-01T03:00": 1000
            skipped: {}
            delayed: {}
            """;
        java.nio.file.Files.writeString(stateFile.toPath(), oldState);

        StateStore store = StateStore.load(stateFile, testLogger);
        long now = System.currentTimeMillis() / 1000;
        store.purgeOlderThan(now);

        assertFalse(store.cancelled().containsKey("2020-01-01T03:00"));
    }
}