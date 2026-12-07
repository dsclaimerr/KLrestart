package ru.kotland.klrestart.schedule;

import java.util.ArrayList;
import java.util.List;

/**
 * Cursor over the warning threshold list, kept sorted in descending order.
 * Works in O(1) per tick: a single long comparison `remaining <= current`, no allocations.
 */
public final class WarningCursor {

    private final long[] descending;
    private int index;

    public WarningCursor(List<Long> thresholds) {
        if (thresholds == null || thresholds.isEmpty()) {
            descending = new long[0];
        } else {
            List<Long> copy = new ArrayList<>(thresholds);
            copy.sort(Long::compare);
            // deduplication
            List<Long> unique = new ArrayList<>(copy.size());
            Long prev = null;
            for (Long value : copy) {
                if (prev == null || !value.equals(prev)) {
                    unique.add(value);
                }
                prev = value;
            }
            descending = new long[unique.size()];
            // fill in descending order directly — no Arrays.reverse needed for primitives
            for (int i = 0; i < descending.length; i++) {
                descending[i] = unique.get(unique.size() - 1 - i);
            }
        }
        index = 0;
    }

    public boolean isEmpty() {
        return descending.length == 0;
    }

    /** Nearest not-yet-fired threshold (in seconds), or -1 if all fired. */
    public long peek() {
        return index < descending.length ? descending[index] : -1L;
    }

    /** Whether the nearest threshold has been reached for the given remaining time (seconds to slot). */
    public boolean isDue(long remainingSeconds) {
        return index < descending.length && remainingSeconds <= descending[index];
    }

    /** Threshold fired — move to the next one. */
    public void advance() {
        if (index < descending.length) {
            index++;
        }
    }

    public void reset() {
        index = 0;
    }
}
