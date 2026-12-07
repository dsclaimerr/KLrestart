package ru.kotland.klrestart.util;

/**
 * Generic three-form word declension helper (one / few / many).
 * Used to pick the correct plural form for the "%remaining%" placeholder.
 * The same rule drives Russian (день/дня/дней) and English (day/days/days,
 * where "few" and "many" happen to be identical) forms.
 */
public final class Pluralizer {

    private Pluralizer() {
    }

    /**
     * @param n    quantity (negative values are treated as 0)
     * @param one  form for 1, 21, 31...
     * @param few  form for 2, 3, 4 (except 11-14)
     * @param many form for everything else
     */
    public static String plural(int n, String one, String few, String many) {
        if (n < 0) n = 0;
        int lastTwo = n % 100;
        int last = n % 10;
        if (last == 1 && lastTwo != 11) {
            return one;
        }
        if (last >= 2 && last <= 4 && (lastTwo < 12 || lastTwo > 14)) {
            return few;
        }
        return many;
    }
}
