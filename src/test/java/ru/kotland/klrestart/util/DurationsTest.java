package ru.kotland.klrestart.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class DurationsTest {

    @Test
    public void testParseSeconds() {
        assertEquals(45, Durations.parseSeconds("45s"));
        assertEquals(600, Durations.parseSeconds("10m"));
        assertEquals(5400, Durations.parseSeconds("1h30m"));
        assertEquals(10800, Durations.parseSeconds("03:00"));
        assertEquals(30, Durations.parseSeconds("30"));
        assertEquals(-1, Durations.parseSeconds("invalid"));
        assertEquals(-1, Durations.parseSeconds("25:00")); // hours >= 24 in HH:mm is invalid
    }

    @Test
    public void testFormatShort() {
        assertEquals("1 ч 30 мин", Durations.formatShort("ru", 5400));
        assertEquals("45 с", Durations.formatShort("ru", 45));
        assertEquals("1 h 30 m", Durations.formatShort("en", 5400));
        assertEquals("45 s", Durations.formatShort("en", 45));
    }

    @Test
    public void testFormatRemaining() {
        assertEquals("1 час 30 минут", Durations.formatRemaining("ru", 5400));
        assertEquals("1 hour 30 minutes", Durations.formatRemaining("en", 5400));
        assertEquals("45 секунд", Durations.formatRemaining("ru", 45));
        assertEquals("45 seconds", Durations.formatRemaining("en", 45));
        assertEquals("0 seconds", Durations.formatRemaining("en", 0));
    }

    @Test
    public void testPluralizer() {
        assertEquals("минута", Pluralizer.plural(1, "минута", "минуты", "минут"));
        assertEquals("минуты", Pluralizer.plural(3, "минута", "минуты", "минут"));
        assertEquals("минут", Pluralizer.plural(11, "минута", "минуты", "минут"));
        assertEquals("минут", Pluralizer.plural(25, "минута", "минуты", "минут"));
    }
}
