package ru.kotland.klrestart.schedule;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.function.Predicate;

/**
 * Slot planner based on java.time: absolute epoch seconds, resilient to date
 * rollovers past midnight and to system clock jumps (time is always re-checked
 * from "now"). Pure class — no Bukkit, fully testable.
 */
public final class SlotPlanner {

    /** Nearest (or next) slot. */
    public record NextSlot(long epochSecond, Slot slot, LocalDate slotDate, String key) {
    }

    private static final int SEARCH_DAYS = 372; // covers any weekday combination

    private SlotPlanner() {
    }

    /** Nearest slot at time &gt;= the given point, honoring weekday filters and blocked keys. */
    public static NextSlot nextSlot(ZonedDateTime from, List<Slot> slots, ZoneId zone, Predicate<String> blocked) {
        long fromSec = from.toEpochSecond();
        LocalDate startDay = from.withZoneSameInstant(zone).toLocalDate();
        for (int day = 0; day < SEARCH_DAYS; day++) {
            LocalDate date = startDay.plusDays(day);
            // Slots in the config may not be sorted by time — take the earliest one for the day.
            Slot bestSlot = null;
            long bestEpoch = Long.MAX_VALUE;
            for (Slot slot : slots) {
                if (!slot.enabled() || !matchesWeekday(slot, date)) {
                    continue;
                }
                String key = slot.key(date);
                if (blocked != null && blocked.test(key)) {
                    continue;
                }
                long epoch = date.atTime(slot.time()).atZone(zone).toEpochSecond();
                if (epoch >= fromSec && epoch < bestEpoch) {
                    bestEpoch = epoch;
                    bestSlot = slot;
                }
            }
            if (bestSlot != null) {
                return new NextSlot(bestEpoch, bestSlot, date, bestSlot.key(date));
            }
        }
        return null;
    }

    /** Latest slot strictly before the given point (used for grace-period checks). */
    public static NextSlot lastBefore(ZonedDateTime from, List<Slot> slots, ZoneId zone) {
        long fromSec = from.toEpochSecond();
        LocalDate startDay = from.withZoneSameInstant(zone).toLocalDate();
        NextSlot best = null;
        for (int day = -1; day <= 0; day++) {
            LocalDate date = startDay.plusDays(day);
            for (Slot slot : slots) {
                if (!slot.enabled() || !matchesWeekday(slot, date)) {
                    continue;
                }
                long epoch = date.atTime(slot.time()).atZone(zone).toEpochSecond();
                if (epoch < fromSec && (best == null || epoch > best.epochSecond())) {
                    best = new NextSlot(epoch, slot, date, slot.key(date));
                }
            }
        }
        return best;
    }

    /** The slot that follows the given one (for advance/skip/delay). */
    public static NextSlot after(NextSlot current, List<Slot> slots, ZoneId zone, Predicate<String> blocked) {
        ZonedDateTime from = ZonedDateTime.ofInstant(
                Instant.ofEpochSecond(current.epochSecond() + 1), zone);
        return nextSlot(from, slots, zone, blocked);
    }

    /** Epoch of the next calendar midnight in the zone (for O(1) date-change detection via long comparison). */
    public static long nextMidnightEpoch(ZonedDateTime now, ZoneId zone) {
        ZonedDateTime inZone = now.withZoneSameInstant(zone);
        return inZone.toLocalDate()
                .plusDays(1)
                .atStartOfDay(zone)
                .toEpochSecond();
    }

    private static boolean matchesWeekday(Slot slot, LocalDate date) {
        return slot.weekdays().isEmpty() || slot.weekdays().contains(date.getDayOfWeek());
    }
}
