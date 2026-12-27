package ru.kotland.klrestart.config;

import org.bukkit.configuration.file.YamlConfiguration;
import ru.kotland.klrestart.schedule.Slot;
import ru.kotland.klrestart.util.Durations;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.zone.ZoneRulesException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Immutable snapshot of config.yml. Loaded via the static {@link #load};
 * invalid values → warning in log + default, never throws exceptions.
 */
public final class Config {

    /** Supported message-file languages. */
    public static final Set<String> LANGUAGES = Set.of("en", "ru");

    /** Built-in global thresholds: applied when a legacy config has no {@code thresholds}
     *  key. Mirrors the bundled default config.yml. */
    static final List<String> DEFAULT_THRESHOLDS = List.of(
            "30m", "15m", "10m", "5m", "1m", "30s", "10s", "5s", "4s", "3s");

    public final File file;
    public final int configVersion;
    public final ZoneId zone;
    public final List<Slot> slots;
    public final List<Long> globalThresholds;
    public final boolean chatEnabled;
    public final boolean titleEnabled;
    public final int titleFadeIn;
    public final int titleStay;
    public final int titleFadeOut;
    public final boolean soundEnabled;
    public final String soundName;
    public final double soundVolume;
    public final double soundPitch;
    public final boolean kickEnabled;
    public final List<String> preCommands;
    public final int preDelayTicks;
    public final List<String> restartChain;
    public final boolean finalShutdown;
    public final int chainDelayTicks;
    /** Watchdog window (seconds) after the restart command is dispatched: if the server is
     * still running after it, the chain is treated as failed and the schedule recovers.
     * 0 disables the watchdog. */
    public final int watchdogSeconds;
    public final boolean skipWhenEmpty;
    public final boolean confirmEnabled;
    public final String confirmWord;
    public final int confirmTimeoutSec;
    public final long delayLimitSec;
    public final boolean debug;
    /** Message language: "en" (default) or "ru". */
    public final String language;

    Config(File file, int configVersion, ZoneId zone,
           List<Slot> slots, List<Long> globalThresholds,
           boolean chatEnabled, boolean titleEnabled, int titleFadeIn, int titleStay, int titleFadeOut,
           boolean soundEnabled, String soundName, double soundVolume, double soundPitch,
           boolean kickEnabled, List<String> preCommands, int preDelayTicks,
           List<String> restartChain, boolean finalShutdown, int chainDelayTicks,
           int watchdogSeconds,
           boolean skipWhenEmpty, boolean confirmEnabled, String confirmWord, int confirmTimeoutSec,
           long delayLimitSec, boolean debug, String language) {
        this.file = file;
        this.configVersion = configVersion;
        this.zone = zone;
        this.slots = List.copyOf(slots);
        this.globalThresholds = List.copyOf(globalThresholds);
        this.chatEnabled = chatEnabled;
        this.titleEnabled = titleEnabled;
        this.titleFadeIn = titleFadeIn;
        this.titleStay = titleStay;
        this.titleFadeOut = titleFadeOut;
        this.soundEnabled = soundEnabled;
        this.soundName = soundName;
        this.soundVolume = soundVolume;
        this.soundPitch = soundPitch;
        this.kickEnabled = kickEnabled;
        this.preCommands = List.copyOf(preCommands);
        this.preDelayTicks = preDelayTicks;
        this.restartChain = List.copyOf(restartChain);
        this.finalShutdown = finalShutdown;
        this.chainDelayTicks = chainDelayTicks;
        this.watchdogSeconds = watchdogSeconds;
        this.skipWhenEmpty = skipWhenEmpty;
        this.confirmEnabled = confirmEnabled;
        this.confirmWord = confirmWord;
        this.confirmTimeoutSec = confirmTimeoutSec;
        this.delayLimitSec = delayLimitSec;
        this.debug = debug;
        this.language = language;
    }

    public static Config load(File file, Logger logger) {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        if (!file.exists()) {
            // saveDefaultConfig() normally copies the bundled resource before this point,
            // but be robust: if the file is missing, seed it from the jar resource instead
            // of parsing an empty configuration.
            try (java.io.InputStream in = Config.class.getResourceAsStream("/config.yml")) {
                if (in != null) {
                    java.nio.file.Files.copy(in, file.toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    yaml = YamlConfiguration.loadConfiguration(file);
                }
            } catch (Exception e) {
                logger.warning("Failed to seed config.yml from defaults: " + e.getMessage());
            }
        } else if (yaml.get("config-version") == null) {
            // An existing file without config-version must NEVER be overwritten from the
            // jar: it is the admin's file (older version or hand-edited). Load it as-is;
            // every missing key falls back to the built-in default during parsing below.
            logger.warning("config.yml has no 'config-version'; keeping the file as-is, "
                    + "missing keys will use built-in defaults");
        }

        ZoneId zone = ZoneId.of("Europe/Moscow");
        String zoneRaw = yaml.getString("time-zone", "Europe/Moscow");
        try {
            zone = ZoneId.of(zoneRaw);
        } catch (ZoneRulesException e) {
            logger.warning("Invalid time zone '" + zoneRaw + "', using Europe/Moscow instead");
        }

        String language = yaml.getString("language", "en").trim().toLowerCase(Locale.ROOT);
        if (!LANGUAGES.contains(language)) {
            logger.warning("Invalid language '" + language + "' (supported: " + LANGUAGES + "), using 'en'");
            language = "en";
        }

        List<Slot> slots = new ArrayList<>();
        List<?> scheduleRaw = yaml.getList("schedule", List.of());
        for (Object item : scheduleRaw) {
            // YamlConfiguration loads list items as Map, not ConfigurationSection
            java.util.Map<String, Object> map;
            if (item instanceof org.bukkit.configuration.ConfigurationSection section) {
                map = section.getValues(false);
            } else if (item instanceof java.util.Map) {
                map = (java.util.Map<String, Object>) item;
            } else {
                logger.warning("Invalid schedule entry (not a block): " + item);
                continue;
            }
            String timeRaw = map.get("time") instanceof String s ? s : "";
            LocalTime time;
            try {
                time = LocalTime.parse(timeRaw);
            } catch (Exception e) {
                logger.warning("Invalid slot time '" + timeRaw + "', slot skipped");
                continue;
            }
            boolean enabled = map.get("enabled") instanceof Boolean b ? b : true;
            Set<java.time.DayOfWeek> weekdays = new HashSet<>();
            if (map.get("weekdays") instanceof List<?> daysList) {
                for (Object dayRaw : daysList) {
                    java.time.DayOfWeek day = Slot.parseDay(dayRaw.toString());
                    if (day == null) {
                        logger.warning("Unknown day of week '" + dayRaw + "' in slot " + timeRaw);
                    } else {
                        weekdays.add(day);
                    }
                }
            }
            List<Long> thresholds = new ArrayList<>();
            if (map.get("thresholds") instanceof List<?> thList) {
                for (Object tRaw : thList) {
                    long parsed = Durations.parseSeconds(tRaw.toString());
                    if (parsed <= 0) {
                        logger.warning("Invalid threshold '" + tRaw + "' in slot " + timeRaw);
                    } else {
                        thresholds.add(parsed);
                    }
                }
            }
            slots.add(new Slot(String.format("%02d:%02d", time.getHour(), time.getMinute()),
                    time, weekdays, enabled, thresholds));
        }

        List<Long> globalThresholds;
        if (yaml.get("thresholds") == null) {
            // Legacy config without the key: apply the built-in defaults instead of
            // silently disabling all pre-restart warnings (globalThresholds feeds
            // every slot that has no thresholds of its own).
            logger.warning("No 'thresholds' key in config.yml, using built-in defaults: "
                    + DEFAULT_THRESHOLDS);
            globalThresholds = parseGlobalThresholds(new ArrayList<>(DEFAULT_THRESHOLDS), logger);
        } else {
            // An explicit empty list still means "no global thresholds".
            globalThresholds = parseGlobalThresholds(yaml.getStringList("thresholds"), logger);
        }

        boolean chatEnabled = yaml.getBoolean("notifications.chat.enabled", true);
        boolean titleEnabled = yaml.getBoolean("notifications.title.enabled", true);
        int titleFadeIn = positiveInt(yaml, "notifications.title.fade-in", 2);
        int titleStay = positiveInt(yaml, "notifications.title.stay", 13);
        int titleFadeOut = positiveInt(yaml, "notifications.title.fade-out", 4);
        boolean soundEnabled = yaml.getBoolean("notifications.sound.enabled", true);
        String soundName = yaml.getString("notifications.sound.sound", "minecraft:block_note_block_pling");
        double soundVolume = yaml.getDouble("notifications.sound.volume", 0.6);
        double soundPitch = yaml.getDouble("notifications.sound.pitch", 1.0);

        boolean kickEnabled = yaml.getBoolean("restart.kick.enabled", false);
        List<String> preCommands = sanitizeStringList(yaml.getStringList("restart.pre-commands"),
                List.of("save-all"), logger, "restart.pre-commands");
        int preDelayTicks = Math.max(0, yaml.getInt("restart.pre-delay-ticks", 20));
        List<String> restartChain = sanitizeStringList(yaml.getStringList("restart.chain"),
                List.of("restart", "spigot:restart"), logger, "restart.chain");
        if (restartChain.isEmpty()) {
            restartChain = List.of("restart", "spigot:restart");
        }
        boolean finalShutdown = yaml.getBoolean("restart.final-shutdown", true);
        int chainDelayTicks = Math.max(0, yaml.getInt("restart.chain-delay-ticks", 40));
        int watchdogSeconds = Math.max(0, yaml.getInt("restart.watchdog-seconds", 60));
        boolean skipWhenEmpty = yaml.getBoolean("restart.skip-when-empty", false);

        boolean confirmEnabled = yaml.getBoolean("confirm.enabled", true);
        String confirmWord = yaml.getString("confirm.word", "confirm");
        int confirmTimeoutSec = positiveInt(yaml, "confirm.timeout-seconds", 30);

        long delayLimitSec = Durations.parseSeconds(yaml.getString("delay-limit", "2h"));
        if (delayLimitSec <= 0) {
            logger.warning("Invalid delay-limit '" + yaml.getString("delay-limit") + "', using 2h");
            delayLimitSec = 2 * 3600;
        }

        boolean debug = yaml.getBoolean("debug", false);
        int configVersion = yaml.getInt("config-version", 1);

        return new Config(file, configVersion, zone, slots, globalThresholds,
                chatEnabled, titleEnabled, titleFadeIn, titleStay, titleFadeOut,
                soundEnabled, soundName, soundVolume, soundPitch,
                kickEnabled, preCommands, preDelayTicks, restartChain, finalShutdown, chainDelayTicks,
                watchdogSeconds,
                skipWhenEmpty, confirmEnabled, confirmWord, confirmTimeoutSec, delayLimitSec, debug,
                language);
    }

    /**
     * Persist the given slot list back to config.yml (schedule add/remove/toggle).
     * Comment-preserving: only the top-level {@code schedule:} block is rewritten;
     * every other line (including all comments) is left byte-intact. If the file
     * has no {@code schedule:} key, the block is appended at the end.
     */
    public void saveSchedule(List<Slot> newSlots, Logger logger) {
        try {
            List<String> lines = java.nio.file.Files.readAllLines(file.toPath(), java.nio.charset.StandardCharsets.UTF_8);
            List<String> block = renderScheduleBlock(newSlots);

            int start = -1;
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).matches("schedule\\s*:(.*)")) {
                    start = i;
                    break;
                }
            }

            List<String> out = new ArrayList<>();
            if (start == -1) {
                out.addAll(lines);
                while (!out.isEmpty() && out.get(out.size() - 1).isBlank()) {
                    out.remove(out.size() - 1);
                }
                if (!out.isEmpty()) {
                    out.add("");
                }
                out.addAll(block);
            } else {
                // End of the block: last consecutive indented / blank line.
                int end = start;
                for (int i = start + 1; i < lines.size(); i++) {
                    String l = lines.get(i);
                    if (l.isBlank() || l.startsWith(" ") || l.startsWith("\t")) {
                        end = i;
                    } else {
                        break;
                    }
                }
                out.addAll(lines.subList(0, start));
                out.addAll(block);
                out.add(""); // single blank line separating the sections
                out.addAll(lines.subList(end + 1, lines.size()));
            }
            java.nio.file.Files.write(file.toPath(), out, java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            logger.severe("Failed to save schedule to config.yml: " + e.getMessage());
        }
    }

    /** Render the {@code schedule:} YAML block for the given slots. */
    private static List<String> renderScheduleBlock(List<Slot> slots) {
        List<String> block = new ArrayList<>();
        if (slots.isEmpty()) {
            block.add("schedule: []");
            return block;
        }
        block.add("schedule:");
        for (Slot s : slots) {
            block.add("  - time: \"" + s.label() + "\"");
            block.add("    enabled: " + (s.enabled() ? "true" : "false"));
            if (!s.weekdays().isEmpty()) {
                String days = s.weekdays().stream().map(Slot::dayName)
                        .sorted().collect(java.util.stream.Collectors.joining(", "));
                block.add("    weekdays: [" + days + "]");
            }
            if (!s.thresholds().isEmpty()) {
                String th = s.thresholds().stream().map(v -> v + "s")
                        .collect(java.util.stream.Collectors.joining(", "));
                block.add("    thresholds: [" + th + "]");
            }
        }
        return block;
    }

    /** Parse the {@code thresholds} list into seconds; invalid entries are skipped
     *  with a log warning (an empty result means "no global thresholds"). */
    private static List<Long> parseGlobalThresholds(List<?> raw, Logger logger) {
        List<Long> out = new ArrayList<>();
        for (Object tRaw : raw) {
            long parsed = Durations.parseSeconds(tRaw.toString());
            if (parsed <= 0) {
                logger.warning("Invalid global threshold '" + tRaw + "'");
            } else {
                out.add(parsed);
            }
        }
        return out;
    }

    private static int positiveInt(YamlConfiguration yaml, String path, int def) {
        int value = yaml.getInt(path, def);
        return value > 0 ? value : def;
    }

    private static List<String> sanitizeStringList(List<?> raw, List<String> fallback,
                                                    Logger logger, String path) {
        List<String> out = new ArrayList<>();
        if (raw == null || raw.isEmpty()) {
            return new ArrayList<>(fallback);
        }
        for (Object item : raw) {
            String s = item.toString().trim();
            if (!s.isEmpty()) {
                out.add(s);
            }
        }
        if (out.isEmpty()) {
            logger.warning("Empty list at " + path + ", using default: " + fallback);
            out = new ArrayList<>(fallback);
        }
        return out;
    }
}
