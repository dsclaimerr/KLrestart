package ru.kotland.klrestart.util;

import java.util.Locale;

/**
 * Duration parsing and formatting.
 * Supported input formats: "45s", "10m", "1h30m", "1h30m45s", "30" (plain seconds), "HH:mm".
 * All methods are pure — no Bukkit, no heavy allocations.
 */
public final class Durations {

    /** Maximum allowed duration in seconds (~47 years). Overflow protection. */
    public static final long MAX_SECONDS = 1_000_000_000L;

    private Durations() {
    }

    /**
     * @param input string in any of the supported formats
     * @return duration in seconds, or -1 if the value is invalid
     */
    public static long parseSeconds(String input) {
        if (input == null) {
            return -1;
        }
        String s = input.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty()) {
            return -1;
        }
        // HH:mm
        int colon = s.indexOf(':');
        if (colon > 0) {
            if (s.indexOf(':', colon + 1) != -1) {
                return -1; // more than one colon — not a time
            }
            String h = s.substring(0, colon);
            String m = s.substring(colon + 1);
            if (!h.chars().allMatch(Character::isDigit) || !m.chars().allMatch(Character::isDigit)) {
                return -1;
            }
            try {
                int hours = Integer.parseInt(h);
                int minutes = Integer.parseInt(m);
                if (hours >= 24 || minutes >= 60) {
                    return -1;
                }
                return hours * 3600L + minutes * 60L;
            } catch (NumberFormatException e) {
                return -1;
            }
        }
        // Plain seconds
        if (s.chars().allMatch(Character::isDigit)) {
            try {
                long value = Long.parseLong(s);
                return value > MAX_SECONDS ? -1 : value;
            } catch (NumberFormatException e) {
                return -1;
            }
        }
        // 1h30m45s
        long total = 0;
        int found = 0;
        int i = 0;
        while (i < s.length()) {
            int j = i;
            while (j < s.length() && Character.isDigit(s.charAt(j))) {
                j++;
            }
            if (j == i) {
                return -1; // a digit is required
            }
            long number;
            try {
                number = Long.parseLong(s.substring(i, j));
            } catch (NumberFormatException e) {
                return -1;
            }
            if (j >= s.length()) {
                return -1; // a suffix must follow the number
            }
            char suffix = s.charAt(j);
            i = j + 1;
            switch (suffix) {
                case 'h' -> {
                    total += number * 3600L;
                    found++;
                }
                case 'm' -> {
                    total += number * 60L;
                    found++;
                }
                case 's' -> {
                    total += number;
                    found++;
                }
                default -> {
                    return -1;
                }
            }
        }
        if (found == 0 || total > MAX_SECONDS) {
            return -1;
        }
        return total;
    }

    public static boolean isValid(String input) {
        return parseSeconds(input) >= 0;
    }

    /**
     * Abbreviated form for "%delay%": EN "1 h 30 m" / "45 s", RU "1 ч 30 мин" / "45 с".
     *
     * @param lang language code ("en", "ru"); anything else is treated as "en"
     */
    public static String formatShort(String lang, long seconds) {
        if (seconds <= 0) {
            return "0";
        }
        boolean ru = "ru".equalsIgnoreCase(lang);
        String hUnit = ru ? "ч" : "h";
        String mUnit = ru ? "мин" : "m";
        String sUnit = ru ? "с" : "s";
        StringBuilder sb = new StringBuilder();
        long h = seconds / 3600;
        long m = (seconds % 3600) / 60;
        long s = seconds % 60;
        if (h > 0) {
            sb.append(h).append(' ').append(hUnit);
        }
        if (m > 0) {
            if (h > 0) {
                sb.append(' ');
            }
            sb.append(m).append(' ').append(mUnit);
        }
        if (s > 0) {
            if (h > 0 || m > 0) {
                sb.append(' ');
            }
            sb.append(s).append(' ').append(sUnit);
        }
        return sb.toString();
    }

    /**
     * Word form for "%remaining%": EN "1 hour 30 minutes" / "45 seconds",
     * RU "1 час 30 минут" / "45 секунд" (correct plural forms per locale).
     *
     * @param lang language code ("en", "ru"); anything else is treated as "en"
     */
    public static String formatRemaining(String lang, long seconds) {
        if (seconds <= 0) {
            return "ru".equalsIgnoreCase(lang) ? "0 секунд" : "0 seconds";
        }
        boolean ru = "ru".equalsIgnoreCase(lang);
        long days = seconds / 86_400;
        long h = (seconds % 86_400) / 3600;
        long m = (seconds % 3600) / 60;
        long s = seconds % 60;
        StringBuilder sb = new StringBuilder();
        if (days > 0) {
            sb.append(days).append(' ')
                    .append(Pluralizer.plural((int) days, ru ? "день" : "day",
                            ru ? "дня" : "days", ru ? "дней" : "days")).append(' ');
        }
        if (h > 0) {
            sb.append(h).append(' ')
                    .append(Pluralizer.plural((int) h, ru ? "час" : "hour",
                            ru ? "часа" : "hours", ru ? "часов" : "hours"));
            if (m > 0 || s > 0) {
                sb.append(' ');
            }
        }
        if (m > 0) {
            sb.append(m).append(' ')
                    .append(Pluralizer.plural((int) m, ru ? "минута" : "minute",
                            ru ? "минуты" : "minutes", ru ? "минут" : "minutes"));
            if (s > 0) {
                sb.append(' ');
            }
        }
        if (s > 0 || sb.isEmpty() && h == 0) {
            sb.append(s).append(' ')
                    .append(Pluralizer.plural((int) s, ru ? "секунда" : "second",
                            ru ? "секунды" : "seconds", ru ? "секунд" : "seconds"));
        }
        return sb.toString();
    }
}
