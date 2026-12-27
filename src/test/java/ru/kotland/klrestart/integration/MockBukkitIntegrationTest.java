package ru.kotland.klrestart.integration;

import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import ru.kotland.klrestart.KLrestartPlugin;
import ru.kotland.klrestart.command.KlrestartCommand;
import ru.kotland.klrestart.config.Config;
import ru.kotland.klrestart.config.Messages;
import ru.kotland.klrestart.config.StateStore;
import ru.kotland.klrestart.notification.Notifier;
import ru.kotland.klrestart.restart.Orchestrator;

import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * MockBukkit integration tests for command handling, permission checks, chat/title notifications.
 */
class MockBukkitIntegrationTest {

    private static final ZoneId MOW = ZoneId.of("Europe/Moscow");

    private ServerMock serverMock;
    private KLrestartPlugin mockPlugin;
    private Config testConfig;
    private StateStore testState;
    private Messages testMessages;
    private Logger testLogger;
    private File configFile;
    private File stateFile;
    private File messagesFile;

    @BeforeEach
    void setup(@TempDir Path temp) throws Exception {
        serverMock = MockBukkit.mock();
        testLogger = Logger.getLogger("test");

        configFile = temp.resolve("config.yml").toFile();
        stateFile = temp.resolve("state.yml").toFile();
        messagesFile = temp.resolve("messages.yml").toFile();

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
            reload-busy: "Reload skipped — a restart is already in progress."
            restart-failed: "Restart was not executed: no valid command found, shutdown disabled. The schedule has been recovered."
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
        testMessages = Messages.load(messagesFile, testLogger);

        mockPlugin = mock(KLrestartPlugin.class);

        when(mockPlugin.config()).thenReturn(testConfig);
        when(mockPlugin.state()).thenReturn(testState);
        when(mockPlugin.messages()).thenReturn(testMessages);
        when(mockPlugin.logger()).thenReturn(testLogger);
        when(mockPlugin.getServer()).thenReturn(serverMock);
        when(mockPlugin.isEnabled()).thenReturn(true);
        when(mockPlugin.getName()).thenReturn("KLrestart");

        // Real Notifier so broadcasts reach online players
        Notifier realNotifier = new Notifier(mockPlugin);
        when(mockPlugin.notifier()).thenReturn(realNotifier);

        Orchestrator orchestrator = new Orchestrator(mockPlugin);
        ZonedDateTime start = ZonedDateTime.of(2026, 12, 9, 10, 0, 0, 0, MOW);
        Method initMethod = Orchestrator.class.getDeclaredMethod("init", long.class);
        initMethod.setAccessible(true);
        initMethod.invoke(orchestrator, start.toEpochSecond());
        when(mockPlugin.orchestrator()).thenReturn(orchestrator);

        doAnswer(inv -> {
            testConfig = Config.load(configFile, testLogger);
            testState = StateStore.load(stateFile, testLogger);
            testMessages = Messages.load(messagesFile, testLogger);
            when(mockPlugin.config()).thenReturn(testConfig);
            when(mockPlugin.state()).thenReturn(testState);
            when(mockPlugin.messages()).thenReturn(testMessages);
            return true;
        }).when(mockPlugin).reload();

        // Register permissions like plugin.yml would
        serverMock.getPluginManager().addPermission(new Permission("klrestart.status", "View /klrestart status", PermissionDefault.TRUE));
        serverMock.getPluginManager().addPermission(new Permission("klrestart.now", "Run /klrestart now", PermissionDefault.OP));
        serverMock.getPluginManager().addPermission(new Permission("klrestart.cancel", "Cancel/resume/skip", PermissionDefault.OP));
        serverMock.getPluginManager().addPermission(new Permission("klrestart.delay", "Delay next slot", PermissionDefault.OP));
        serverMock.getPluginManager().addPermission(new Permission("klrestart.schedule", "Edit schedule", PermissionDefault.OP));
        serverMock.getPluginManager().addPermission(new Permission("klrestart.reload", "Reload config", PermissionDefault.OP));
        serverMock.getPluginManager().addPermission(new Permission("klrestart.admin", "Admin: test notifications", PermissionDefault.OP));
        serverMock.getPluginManager().addPermission(new Permission("klrestart.notify", "Receive notifications", PermissionDefault.TRUE));

        KlrestartCommand command = new KlrestartCommand(mockPlugin);
        serverMock.getCommandMap().register("klrestart", new org.bukkit.command.Command("klrestart") {
            @Override
            public boolean execute(org.bukkit.command.CommandSender sender, String commandLabel, String[] args) {
                return command.onCommand(sender, this, commandLabel, args);
            }
            @Override
            public java.util.List<String> tabComplete(org.bukkit.command.CommandSender sender, String alias, String[] args) {
                return command.onTabComplete(sender, this, alias, args);
            }
        });
    }

    @AfterEach
    void teardown() {
        MockBukkit.unmock();
    }

    /** Helper: player with gateway status permission + notify + one extra node. */
    private PlayerMock permPlayer(String extraNode) {
        PlayerMock p = serverMock.addPlayer();
        p.addAttachment(mockPlugin, "klrestart.status", true);
        p.addAttachment(mockPlugin, "klrestart.notify", true);
        if (extraNode != null) {
            p.addAttachment(mockPlugin, extraNode, true);
        }
        return p;
    }

    @Test
    void statusCommandShowsNextRestart() {
        PlayerMock player = permPlayer(null);
        player.performCommand("klrestart status");
        String msg = player.nextMessage();
        assertNotNull(msg);
        assertTrue(msg.contains("Next:"), "Status message should contain next restart time: " + msg);
    }

    @Test
    void statusCommandWithoutPermissionDenied() {
        PlayerMock player = serverMock.addPlayer();
        // default perms: klrestart.status defaults to TRUE, so explicitly revoke
        player.addAttachment(mockPlugin, "klrestart.status", false);
        player.performCommand("klrestart status");
        String msg = player.nextMessage();
        assertNotNull(msg);
        assertTrue(msg.contains("Insufficient permission"), "Should show denied message: " + msg);
    }

    @Test
    void nowCommandWithPermission() {
        PlayerMock player = permPlayer("klrestart.now");
        player.performCommand("klrestart now");
        String msg = player.nextMessage();
        assertNotNull(msg);
        assertTrue(msg.contains("Confirm:"), "Should ask for confirmation: " + msg);
    }

    @Test
    void nowCommandWithoutPermissionDenied() {
        PlayerMock player = serverMock.addPlayer();
        player.addAttachment(mockPlugin, "klrestart.status", false);
        player.performCommand("klrestart now");
        String msg = player.nextMessage();
        assertNotNull(msg);
        assertTrue(msg.contains("Insufficient permission"), "Should show denied message: " + msg);
    }

    @Test
    void cancelCommandWithPermission() {
        PlayerMock player = permPlayer("klrestart.cancel");
        player.performCommand("klrestart cancel");
        String msg = player.nextMessage();
        assertNotNull(msg);
        assertTrue(msg.contains("cancelled") || msg.contains("Nothing to cancel"),
                "Should cancel or say nothing to cancel: " + msg);
    }

    @Test
    void scheduleListCommand() {
        PlayerMock player = permPlayer("klrestart.schedule");
        player.performCommand("klrestart schedule list");
        String msg = player.nextMessage();
        assertNotNull(msg);
        assertTrue(msg.contains("Schedule"), "Should show schedule: " + msg);
    }

    @Test
    void scheduleAddCommand() {
        PlayerMock player = permPlayer("klrestart.schedule");
        player.performCommand("klrestart schedule add 18:00");
        String msg = player.nextMessage();
        assertNotNull(msg);
        assertTrue(msg.contains("Slot 18:00 added"), "Should confirm slot added: " + msg);
    }

    @Test
    void scheduleAddDuplicateFails() {
        PlayerMock player = permPlayer("klrestart.schedule");
        player.performCommand("klrestart schedule add 18:00");
        player.nextMessage(); // consume
        player.performCommand("klrestart schedule add 18:00");
        String msg = player.nextMessage();
        assertNotNull(msg);
        assertTrue(msg.contains("already exists"), "Should reject duplicate: " + msg);
    }

    @Test
    void scheduleRemoveCommand() {
        PlayerMock player = permPlayer("klrestart.schedule");
        player.performCommand("klrestart schedule add 18:00");
        player.nextMessage(); // consume
        player.performCommand("klrestart schedule remove 18:00");
        String msg = player.nextMessage();
        assertNotNull(msg);
        assertTrue(msg.contains("removed"), "Should confirm removal: " + msg);
    }

    @Test
    void scheduleToggleCommand() {
        PlayerMock player = permPlayer("klrestart.schedule");
        player.performCommand("klrestart schedule add 18:00");
        player.nextMessage(); // consume
        player.performCommand("klrestart schedule toggle 18:00");
        String msg = player.nextMessage();
        assertNotNull(msg);
        assertTrue(msg.contains("disabled") || msg.contains("enabled"),
                "Should confirm toggle: " + msg);
    }

    @Test
    void delayCommandWithPermission() {
        PlayerMock player = permPlayer("klrestart.delay");
        player.performCommand("klrestart delay 10m");
        String msg = player.nextMessage();
        assertNotNull(msg);
        assertTrue(msg.contains("delayed") || msg.contains("Nothing to delay"),
                "Should delay or say nothing to delay: " + msg);
    }

    @Test
    void delayExceedsLimitRejected() {
        PlayerMock player = permPlayer("klrestart.delay");
        player.performCommand("klrestart delay 3h");
        String msg = player.nextMessage();
        assertNotNull(msg);
        assertTrue(msg.contains("Delay limit"), "Should reject excessive delay: " + msg);
    }

    @Test
    void reloadCommandWithPermission() {
        PlayerMock player = permPlayer("klrestart.reload");
        player.performCommand("klrestart reload");
        String msg = player.nextMessage();
        assertNotNull(msg);
        assertTrue(msg.contains("reloaded"), "Should confirm reload: " + msg);
    }

    @Test
    void reloadBusyDuringRestarting() {
        PlayerMock player = permPlayer("klrestart.reload");
        // Simulate the RESTARTING guard: the plugin reports the reload as busy.
        // Use doReturn (not when().thenReturn()) because the setup already has a
        // doAnswer for reload() whose nested when() calls would break in-progress state.
        doReturn(false).when(mockPlugin).reload();
        player.performCommand("klrestart reload");
        String msg = player.nextMessage();
        assertNotNull(msg);
        assertTrue(msg.contains("Reload skipped"),
                "Should report reload skipped while a restart is in progress: " + msg);
    }

    @Test
    void testCommandWithPermission() {
        PlayerMock player = permPlayer("klrestart.admin");
        player.performCommand("klrestart test 5m");
        // First message is the broadcasted warning notification
        player.nextMessage();
        // Second message is the test-sent confirmation
        String msg = player.nextMessage();
        assertNotNull(msg);
        assertTrue(msg.contains("Preview"), "Should show preview sent: " + msg);
    }

    @Test
    void helpCommand() {
        PlayerMock player = permPlayer(null);
        player.performCommand("klrestart help");
        String msg = player.nextMessage();
        assertNotNull(msg);
        assertTrue(msg.contains("Commands:"), "Should show help: " + msg);
    }

    @Test
    void unknownSubcommandShowsHelp() {
        PlayerMock player = permPlayer(null);
        player.performCommand("klrestart foobar");
        String msg = player.nextMessage();
        assertNotNull(msg);
        assertTrue(msg.contains("Unknown subcommand"), "Should show unknown subcommand: " + msg);
    }

    @Test
    void permissionNodesRegistered() {
        PluginManager pm = serverMock.getPluginManager();
        assertNotNull(pm.getPermission("klrestart.status"), "klrestart.status should be registered");
        assertNotNull(pm.getPermission("klrestart.now"), "klrestart.now should be registered");
        assertNotNull(pm.getPermission("klrestart.cancel"), "klrestart.cancel should be registered");
        assertNotNull(pm.getPermission("klrestart.delay"), "klrestart.delay should be registered");
        assertNotNull(pm.getPermission("klrestart.schedule"), "klrestart.schedule should be registered");
        assertNotNull(pm.getPermission("klrestart.reload"), "klrestart.reload should be registered");
        assertNotNull(pm.getPermission("klrestart.admin"), "klrestart.admin should be registered");
    }

    @Test
    void permissionDefaults() {
        Permission perm = serverMock.getPluginManager().getPermission("klrestart.status");
        assertEquals(PermissionDefault.TRUE, perm.getDefault(), "klrestart.status should default to TRUE");
        perm = serverMock.getPluginManager().getPermission("klrestart.now");
        assertEquals(PermissionDefault.OP, perm.getDefault(), "klrestart.now should default to OP");
        perm = serverMock.getPluginManager().getPermission("klrestart.cancel");
        assertEquals(PermissionDefault.OP, perm.getDefault(), "klrestart.cancel should default to OP");
    }

    @Test
    void scheduleAddDuringRestartIsBlockedAndConfigUnchanged() throws Exception {
        // A restart in progress: /klrestart schedule add must not touch config.yml
        // (the reload would be refused anyway) and must report the busy notice.
        Orchestrator orchestrator = mockPlugin.orchestrator();
        java.lang.reflect.Field phaseField = Orchestrator.class.getDeclaredField("phase");
        phaseField.setAccessible(true);
        phaseField.set(orchestrator, Orchestrator.Phase.RESTARTING);

        String before = java.nio.file.Files.readString(configFile.toPath());

        PlayerMock player = permPlayer("klrestart.schedule");
        player.performCommand("klrestart schedule add 04:00");
        String msg = player.nextMessage();

        assertNotNull(msg);
        assertTrue(msg.contains("already in progress"),
                "Should report the schedule is busy: " + msg);
        assertEquals(before, java.nio.file.Files.readString(configFile.toPath()),
                "config.yml must not be written while a restart is in progress");
        verify(mockPlugin, never()).reload();

        phaseField.set(orchestrator, Orchestrator.Phase.COUNTING);
    }

    @Test
    void scheduleToggleDuringRestartIsBlockedAndConfigUnchanged() throws Exception {
        Orchestrator orchestrator = mockPlugin.orchestrator();
        java.lang.reflect.Field phaseField = Orchestrator.class.getDeclaredField("phase");
        phaseField.setAccessible(true);
        phaseField.set(orchestrator, Orchestrator.Phase.RESTARTING);

        String before = java.nio.file.Files.readString(configFile.toPath());

        PlayerMock player = permPlayer("klrestart.schedule");
        player.performCommand("klrestart schedule toggle 03:00");
        String msg = player.nextMessage();

        assertNotNull(msg);
        assertTrue(msg.contains("already in progress"),
                "Should report the schedule is busy: " + msg);
        assertEquals(before, java.nio.file.Files.readString(configFile.toPath()),
                "config.yml must not be written while a restart is in progress");
        verify(mockPlugin, never()).reload();

        phaseField.set(orchestrator, Orchestrator.Phase.COUNTING);
    }
}
