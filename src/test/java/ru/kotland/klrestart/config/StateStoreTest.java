package ru.kotland.klrestart.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/** StateStore tests: state.yml write/read, purge, idempotency. */
public class StateStoreTest {

    @TempDir
    Path temp;

    private Logger noOp() {
        return Logger.getLogger("test");
    }

    @Test
    public void loadEmptyFile() {
        Path file = temp.resolve("state.yml");
        StateStore store = StateStore.load(file.toFile(), noOp());
        assertTrue(store.cancelled().isEmpty());
        assertTrue(store.skipped().isEmpty());
    }

    @Test
    public void saveAndReloadRoundtrip() throws Exception {
        Path file = temp.resolve("state.yml");
        StateStore store = StateStore.load(file.toFile(), noOp());
        store.markCancelled("2026-12-09T03:00", 1_000_000);
        store.markSkipped("2026-12-08T12:00", 999_000);
        store.saveNow();

        StateStore reloaded = StateStore.load(file.toFile(), noOp());
        assertEquals(1_000_000L, reloaded.cancelled().get("2026-12-09T03:00"));
        assertEquals(999_000L, reloaded.skipped().get("2026-12-08T12:00"));
    }

    @Test
    public void clearCancelled() {
        Path file = temp.resolve("state.yml");
        StateStore store = StateStore.load(file.toFile(), noOp());
        store.markCancelled("k1", 1);
        store.markCancelled("k2", 2);
        store.clearCancelled();
        assertTrue(store.cancelled().isEmpty());
    }

    @Test
    public void purgeRemovesOldEntries() {
        Path file = temp.resolve("state.yml");
        StateStore store = StateStore.load(file.toFile(), noOp());
        long now = 10_000_000;
        store.markCancelled("old", now - 3 * 24 * 3600); // older than 2 days
        store.markCancelled("fresh", now - 3600);
        store.purgeOlderThan(now);
        assertFalse(store.cancelled().containsKey("old"));
        assertTrue(store.cancelled().containsKey("fresh"));
    }
}
