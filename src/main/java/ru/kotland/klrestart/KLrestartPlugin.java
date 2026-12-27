package ru.kotland.klrestart;

import org.bukkit.Bukkit;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import ru.kotland.klrestart.api.KLRestartApi;
import ru.kotland.klrestart.command.KlrestartCommand;
import ru.kotland.klrestart.config.Config;
import ru.kotland.klrestart.config.Messages;
import ru.kotland.klrestart.config.StateStore;
import ru.kotland.klrestart.hook.KlrestartPlaceholderExpansion;
import ru.kotland.klrestart.notification.Notifier;
import ru.kotland.klrestart.restart.Orchestrator;

import java.io.File;
import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.logging.Logger;

public final class KLrestartPlugin extends JavaPlugin implements KLRestartApi {

    private Config config;
    private Messages messages;
    private StateStore state;
    private Notifier notifier;
    private Orchestrator orchestrator;

    @Override
    public void onEnable() {
        reload();
        
        Bukkit.getServicesManager().register(KLRestartApi.class, this, this, ServicePriority.Normal);
        KlrestartCommand command = new KlrestartCommand(this);
        getCommand("klrestart").setExecutor(command);
        getCommand("klrestart").setTabCompleter(command);
        
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new KlrestartPlaceholderExpansion(this).register();
        }

        Bukkit.getScheduler().runTaskTimer(this, () -> {
            long nowSec = System.currentTimeMillis() / 1000;
            orchestrator.onTick(nowSec);
            if (nowSec % 60 == 0) { // state cleanup once a minute
                state.purgeOlderThan(nowSec);
            }
            // Persist any state changes asynchronously
            state.flushAsync(this);
        }, 0L, 20L);
    }

    @Override
    public void onDisable() {
        orchestrator.reset();
        state.saveNow();
    }

    /**
     * Reload config / messages / state. Refused while a restart is in progress
     * (the orchestrator owns that window, and swapping the config or state
     * under it would corrupt the pending sequence). Before the swap, the
     * outgoing {@link StateStore} is flushed so a dirty state.yml is never
     * lost.
     *
     * @return true — reloaded; false — refused (restart in progress).
     */
    public boolean reload() {
        if (orchestrator != null && orchestrator.phase() == Orchestrator.Phase.RESTARTING) {
            logger().warning("[KLrestart] Reload refused: a restart is already in progress");
            return false;
        }
        saveDefaultConfig();
        this.config = Config.load(new File(getDataFolder(), "config.yml"), getLogger());
        // Language file: messages.yml (en, default) or messages_ru.yml (ru)
        String resource = "ru".equals(this.config.language) ? "messages_ru.yml" : "messages.yml";
        File messagesFile = new File(getDataFolder(), resource);
        if (!messagesFile.exists()) {
            saveResource(resource, false);
        }
        this.messages = Messages.load(messagesFile, getLogger());
        this.messages.refreshPrefix();
        if (this.state != null) {
            // Flush the old store before it is replaced, otherwise unsaved
            // cancelled/skipped marks would be lost with the old instance.
            this.state.saveNow();
        }
        this.state = StateStore.load(new File(getDataFolder(), "state.yml"), getLogger());
        this.notifier = new Notifier(this);
        
        if (this.orchestrator != null) {
            this.orchestrator.reset();
        } else {
            this.orchestrator = new Orchestrator(this);
        }
        this.orchestrator.init(System.currentTimeMillis() / 1000);
        return true;
    }

    public Config config() { return config; }
    public Messages messages() { return messages; }
    public StateStore state() { return state; }
    public Notifier notifier() { return notifier; }
    public Orchestrator orchestrator() { return orchestrator; }
    public Logger logger() { return getLogger(); }

    // API
    @Override public Optional<ZonedDateTime> getNextRestart() { return orchestrator.nextRestart(); }
    @Override public long getTimeRemainingSeconds() { return orchestrator.timeRemainingSec(); }
    @Override public void cancelNext() { orchestrator.cancel(); }
    @Override public void skipNext() { orchestrator.skip(); }
    @Override public void delayNext(long seconds) { orchestrator.delay(seconds); }
    @Override public void restartNow() { orchestrator.forceNow("api"); }
}
