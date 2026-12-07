package ru.kotland.klrestart.schedule;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Threshold cursor tests: O(1) firing, deduplication, final countdown. */
public class WarningCursorTest {

    @Test
    public void emptyCursor() {
        WarningCursor c = new WarningCursor(null);
        assertTrue(c.isEmpty());
        assertEquals(-1L, c.peek());
        assertFalse(c.isDue(0));
    }

    @Test
    public void dueOrderDescending() {
        WarningCursor c = new WarningCursor(List.of(60L, 300L, 600L, 30L));
        // Thresholds are consumed in descending order: 600, 300, 60, 30
        assertEquals(600L, c.peek());
        c.advance();
        assertEquals(300L, c.peek());
        c.advance();
        assertEquals(60L, c.peek());
        c.advance();
        assertEquals(30L, c.peek());
        c.advance();
        assertEquals(-1L, c.peek());
    }

    @Test
    public void isDueTriggersOnRemaining() {
        WarningCursor c = new WarningCursor(List.of(60L, 300L));
        assertFalse(c.isDue(301));  // still above the 300 threshold
        assertTrue(c.isDue(300));   // exactly at the threshold
        c.advance();
        assertFalse(c.isDue(299)); // 300 threshold already fired, next is 60
        assertTrue(c.isDue(60));
        c.advance();
        assertFalse(c.isDue(59));
    }

    @Test
    public void duplicatesCollapsed() {
        WarningCursor c = new WarningCursor(List.of(60L, 60L, 30L, 30L, 30L));
        assertEquals(60L, c.peek());
        c.advance();
        assertEquals(30L, c.peek());
        c.advance();
        assertEquals(-1L, c.peek());
    }

    @Test
    public void resetReturnsToFirst() {
        WarningCursor c = new WarningCursor(List.of(10L, 20L));
        // descending: 20, 10
        assertEquals(20L, c.peek());
        c.advance();
        assertEquals(10L, c.peek());
        c.reset();
        assertEquals(20L, c.peek());
    }
}
