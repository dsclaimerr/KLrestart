package ru.kotland.klrestart.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Russian declension: 1 (one), 2-4 (few), everything else (many),
 * including the 11-14 and 111-114 exceptions. The fixture words are Russian.
 */
public class PluralizerTest {

    private static String p(int n) {
        return Pluralizer.plural(n, "секунда", "секунды", "секунд");
    }

    @Test
    public void forms() {
        assertEquals("секунда", p(1));
        assertEquals("секунды", p(2));
        assertEquals("секунды", p(3));
        assertEquals("секунды", p(4));
        assertEquals("секунд", p(5));
        assertEquals("секунд", p(0));
        assertEquals("секунд", p(11));
        assertEquals("секунда", p(21));
        assertEquals("секунды", p(22));
        assertEquals("секунд", p(25));
        assertEquals("секунда", p(101));
        assertEquals("секунд", p(111));
        assertEquals("секунд", p(112));
        assertEquals("секунда", p(100001));
    }

    @Test
    public void negativeTreatedAsZero() {
        assertEquals("секунд", p(-1));
    }

    @Test
    public void englishUsesSameFormsForFewAndMany() {
        // English has only two forms: "day" and "days" are passed to all three slots.
        assertEquals("hour", Pluralizer.plural(1, "hour", "hours", "hours"));
        assertEquals("hours", Pluralizer.plural(2, "hour", "hours", "hours"));
        assertEquals("hours", Pluralizer.plural(5, "hour", "hours", "hours"));
    }
}
