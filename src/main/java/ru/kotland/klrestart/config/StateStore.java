package ru.kotland.klrestart.config;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * state.yml: cancelled / skipped slots.
 * Key format: "yyyy-MM-ddTHH:mm". Written only on real changes, asynchronously,
 * with cleanup of entries older than 2 days.
 */
public final class StateStore {

    private static final long PURGE_AFTER_SEC = 2L * 24 * 3600;

    private final File file;
    private final Logger logger;
    private final Map<String, Long> cancelled = new HashMap<>();
    private final Map<String, Long> skipped = new HashMap<>();
    private boolean dirty = false;

    private StateStore(File file, Logger logger) {
        this.file = file;
        this.logger = logger;
    }

    public static StateStore load(File file, Logger logger) {
        StateStore store = new StateStore(file, logger);
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        store.cancelled.putAll(readSection(yaml, "cancelled"));
        store.skipped.putAll(readSection(yaml, "skipped"));
        return store;
    }

    public Map<String, Long> cancelled() {
        return cancelled;
    }

    public Map<String, Long> skipped() {
        return skipped;
    }

    public synchronized void markCancelled(String key, long nowSec) {
        cancelled.put(key, nowSec);
        scheduleSave();
    }

    public synchronized void markSkipped(String key, long nowSec) {
        skipped.put(key, nowSec);
        scheduleSave();
    }

    public synchronized void clearCancelled() {
        if (!cancelled.isEmpty()) {
            cancelled.clear();
            scheduleSave();
        }
    }

    /** Remove stale entries (older than 2 days) — called on load and periodically. */
    public synchronized void purgeOlderThan(long nowSec) {
        long cutoff = nowSec - PURGE_AFTER_SEC;
        boolean changed = false;
        changed |= purgeSection(cancelled, cutoff);
        changed |= purgeSection(skipped, cutoff);
        if (changed) {
            scheduleSave();
        }
    }

    /** Change marker — actual file write only when something changed. */
    public void scheduleSave() {
        dirty = true;
    }

    /** Actual file write (asynchronously from the scheduler or synchronously on disable). */
    public void flushAsync(Plugin plugin) {
        if (!dirty) {
            return;
        }
        dirty = false;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> saveNow());
    }

    public synchronized void saveNow() {
        YamlConfiguration yaml = new YamlConfiguration();
        writeSection(yaml, "cancelled", cancelled);
        writeSection(yaml, "skipped", skipped);
        try {
            yaml.save(file);
        } catch (Exception e) {
            logger.severe("Failed to save state.yml: " + e.getMessage());
        }
    }

    private boolean purgeSection(Map<String, Long> section, long cutoff) {
        boolean changed = false;
        Map<String, Long> snapshot = new HashMap<>(section);
        for (Map.Entry<String, Long> entry : snapshot.entrySet()) {
            if (entry.getValue() < cutoff) {
                section.remove(entry.getKey());
                changed = true;
            }
        }
        return changed;
    }

    private static Map<String, Long> readSection(YamlConfiguration yaml, String name) {
        Map<String, Long> out = new HashMap<>();
        for (String key : yaml.getConfigurationSection(name) == null
                ? List.<String>of()
                : yaml.getConfigurationSection(name).getKeys(false)) {
            out.put(key, yaml.getLong(name + "." + key));
        }
        return out;
    }

    private static void writeSection(YamlConfiguration yaml, String name, Map<String, Long> data) {
        for (Map.Entry<String, Long> entry : data.entrySet()) {
            yaml.set(name + "." + entry.getKey(), entry.getValue());
        }
    }
}
