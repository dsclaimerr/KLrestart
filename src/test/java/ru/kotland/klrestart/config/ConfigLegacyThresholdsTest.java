package ru.kotland.klrestart.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Config.load handling of a legacy 'thresholds' key: a config written before
 * the key existed must fall back to the built-in defaults instead of
 * silently disabling every pre-restart warning, while an explicit empty
 * list still means "no global thresholds".
 */
class ConfigLegacyThresholdsTest {

    /** The bundled default thresholds, in seconds (same list as the shipped config.yml). */
    private static final List<Long> DEFAULT_SECONDS =
            List.of(1800L, 900L, 600L, 300L, 60L, 30L, 10L, 5L, 4L, 3L);

    @TempDir
    Path temp;

    private Config load(String content) throws Exception {
        File file = temp.resolve("config.yml").toFile();
        Files.writeString(file.toPath(), content);
        return Config.load(file, Logger.getLogger("test"));
    }

    @Test
    void missingThresholdsKeyFallsBackToDefaults() throws Exception {
        Config config = load("""
                config-version: 1
                language: en
                time-zone: Europe/Moscow
                schedule:
                  - time: "03:00"
                    enabled: true
                """
        );

        assertEquals(DEFAULT_SECONDS, config.globalThresholds,
                "a legacy config without the 'thresholds' key must use the built-in defaults");
    }

    @Test
    void explicitEmptyThresholdsMeansNone() throws Exception {
        Config config = load("""
                config-version: 1
                language: en
                time-zone: Europe/Moscow
                schedule:
                  - time: "03:00"
                    enabled: true
                thresholds: []
                """
        );

        assertTrue(config.globalThresholds.isEmpty(),
                "an explicit empty 'thresholds' list must mean no global thresholds");
    }

    @Test
    void customThresholdsAreParsed() throws Exception {
        Config config = load("""
                config-version: 1
                language: en
                time-zone: Europe/Moscow
                schedule:
                  - time: "03:00"
                    enabled: true
                thresholds:
                  - 5m
                  - 2s
                """
        );

        assertEquals(List.of(300L, 2L), config.globalThresholds);
    }
}
