package ru.kotland.klrestart.schedule;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * One schedule slot: time, optional weekdays, its own set of thresholds.
 * Immutable object — schedule edits create new instances.
 */
public record Slot(
        String label,
        LocalTime time,
        Set<DayOfWeek> weekdays,
        boolean enabled,
        List<Long> thresholds
) {
    public Slot {
        weekdays = weekdays == null ? Set.of() : Set.copyOf(weekdays);
        thresholds = thresholds == null ? List.of() : List.copyOf(thresholds);
    }

    /** Slot key for a specific date: "2026-12-07T03:00" — used in state.yml. */
    public String key(LocalDate date) {
        return date + "T" + label;
    }

    /** Readable weekday name (for configs and messages). */
    public static String dayName(DayOfWeek day) {
        return day.name().toLowerCase(Locale.ROOT);
    }

    /** Parse a weekday name from the config; null if unrecognized. */
    public static DayOfWeek parseDay(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return DayOfWeek.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
