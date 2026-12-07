package ru.kotland.klrestart.schedule;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Slot planner tests: epoch computation, weekday filter, blocking,
 * midnight crossover, grace lookup.
 */
public class SlotPlannerTest {

    private static final ZoneId MOW = ZoneId.of("Europe/Moscow");

    private static Slot slot(String time, Set<DayOfWeek> days, boolean enabled) {
        return new Slot(time, LocalTime.parse(time), days, enabled, List.of(300L, 60L));
    }

    private static final Predicate<String> NONE = key -> false;

    @Test
    public void nextSlotIsUpcomingOne() {
        // Wednesday 05:00 MSK; the nearest 03:00 slot already passed -> next is 12:00 the same day.
        ZonedDateTime from = ZonedDateTime.of(2026, 12, 9, 5, 0, 0, 0, MOW);
        List<Slot> slots = List.of(slot("03:00", Set.of(), true), slot("12:00", Set.of(), true));
        SlotPlanner.NextSlot next = SlotPlanner.nextSlot(from, slots, MOW, NONE);
        assertNotNull(next);
        assertEquals(LocalDate.of(2026, 12, 9), next.slotDate());
        assertEquals(LocalTime.parse("12:00"), next.slot().time());
    }

    @Test
    public void crossesMidnightToNextDay() {
        ZonedDateTime from = ZonedDateTime.of(2026, 12, 9, 23, 30, 0, 0, MOW);
        List<Slot> slots = List.of(slot("03:00", Set.of(), true));
        SlotPlanner.NextSlot next = SlotPlanner.nextSlot(from, slots, MOW, NONE);
        assertEquals(LocalDate.of(2026, 12, 10), next.slotDate());
    }

    @Test
    public void weekdayFilter() {
        // Slot only on Saturdays; start — Monday 07.12.2026.
        ZonedDateTime from = ZonedDateTime.of(2026, 12, 7, 0, 0, 0, 0, MOW);
        List<Slot> slots = List.of(slot("03:00", Set.of(DayOfWeek.SATURDAY), true));
        SlotPlanner.NextSlot next = SlotPlanner.nextSlot(from, slots, MOW, NONE);
        assertEquals(LocalDate.of(2026, 12, 12), next.slotDate()); // 12.12.2026 — Saturday
    }

    @Test
    public void disabledSlotSkipped() {
        ZonedDateTime from = ZonedDateTime.of(2026, 12, 9, 0, 0, 0, 0, MOW);
        List<Slot> slots = List.of(
                new Slot("03:00", LocalTime.parse("03:00"), Set.of(), false, List.of()),
                slot("12:00", Set.of(), true));
        SlotPlanner.NextSlot next = SlotPlanner.nextSlot(from, slots, MOW, NONE);
        assertEquals("12:00", next.slot().label());
    }

    @Test
    public void blockedKeySkipped() {
        ZonedDateTime from = ZonedDateTime.of(2026, 12, 9, 0, 0, 0, 0, MOW);
        List<Slot> slots = List.of(slot("03:00", Set.of(), true), slot("12:00", Set.of(), true));
        // Block key 2026-12-09T03:00
        Predicate<String> blocked = key -> key.equals("2026-12-09T03:00");
        SlotPlanner.NextSlot next = SlotPlanner.nextSlot(from, slots, MOW, blocked);
        assertEquals("12:00", next.slot().label());
        assertEquals(LocalDate.of(2026, 12, 9), next.slotDate());
    }

    @Test
    public void keyFormat() {
        Slot s = slot("03:00", Set.of(), true);
        assertEquals("2026-12-09T03:00", s.key(LocalDate.of(2026, 12, 9)));
    }

    @Test
    public void afterReturnsNextOccurrence() {
        ZonedDateTime from = ZonedDateTime.of(2026, 12, 9, 0, 0, 0, 0, MOW);
        List<Slot> slots = List.of(slot("03:00", Set.of(), true));
        SlotPlanner.NextSlot first = SlotPlanner.nextSlot(from, slots, MOW, NONE);
        SlotPlanner.NextSlot second = SlotPlanner.after(first, slots, MOW, NONE);
        assertEquals(LocalDate.of(2026, 12, 10), second.slotDate());
    }

    @Test
    public void lastBeforeFindsMissedSlot() {
        // Server started at 03:07; last passed slot — 03:00 the same day.
        ZonedDateTime from = ZonedDateTime.of(2026, 12, 9, 3, 7, 0, 0, MOW);
        List<Slot> slots = List.of(slot("03:00", Set.of(), true));
        SlotPlanner.NextSlot last = SlotPlanner.lastBefore(from, slots, MOW);
        assertNotNull(last);
        assertEquals(LocalDate.of(2026, 12, 9), last.slotDate());
        assertEquals(LocalTime.parse("03:00"), last.slot().time());
    }

    @Test
    public void lastBeforeCrossesMidnight() {
        // Server started at 00:30; last passed slot — yesterday 12:00.
        ZonedDateTime from = ZonedDateTime.of(2026, 12, 9, 0, 30, 0, 0, MOW);
        List<Slot> slots = List.of(slot("12:00", Set.of(), true));
        SlotPlanner.NextSlot last = SlotPlanner.lastBefore(from, slots, MOW);
        assertEquals(LocalDate.of(2026, 12, 8), last.slotDate());
    }

    @Test
    public void midnightEpochIsNextCalendarMidnight() {
        ZonedDateTime now = ZonedDateTime.of(2026, 12, 9, 23, 59, 0, 0, MOW);
        long midnight = SlotPlanner.nextMidnightEpoch(now, MOW);
        assertEquals(0, LocalDate.of(2026, 12, 10).atStartOfDay(MOW).toEpochSecond() - midnight);
    }

    @Test
    public void parseDay() {
        assertEquals(DayOfWeek.MONDAY, Slot.parseDay("monday"));
        assertEquals(DayOfWeek.SUNDAY, Slot.parseDay("SUNDAY"));
        assertEquals(null, Slot.parseDay("notaday"));
    }
}
