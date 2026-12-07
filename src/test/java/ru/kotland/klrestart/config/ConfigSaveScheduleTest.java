package ru.kotland.klrestart.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ru.kotland.klrestart.schedule.Slot;

import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Config.saveSchedule comment-preserving block replace test.
 */
class ConfigSaveScheduleTest {

    @TempDir
    Path temp;

    @Test
    void saveSchedulePreservesComments() throws Exception {
        File configFile = temp.resolve("config.yml").toFile();
        
        // Write a config with comments
        String original = """
            # This is a header comment
            config-version: 1
            timezone: Europe/Moscow
            grace-period-seconds: 300
            
            # Schedule section with comments
            schedule:
              # 3 AM slot
              - time: "03:00"
                enabled: true
              # Noon slot
              - time: "12:00"
                enabled: false
            
            # Footer comment
            global-thresholds: [1800, 900, 600, 300, 60, 30, 10, 5, 4, 3, 2, 1]
            """;
        Files.writeString(configFile.toPath(), original);
        
        Config config = Config.load(configFile, Logger.getLogger("test"));
        
        // Create new slots list (toggle 12:00 to true, add 18:00)
        List<Slot> newSlots = List.of(
            new Slot("03:00", LocalTime.parse("03:00"), Set.of(), true, List.of()),
            new Slot("12:00", LocalTime.parse("12:00"), Set.of(), true, List.of()),
            new Slot("18:00", LocalTime.parse("18:00"), Set.of(), true, List.of())
        );
        
        // Call saveSchedule via reflection
        Method saveSchedule = Config.class.getDeclaredMethod("saveSchedule", List.class, Logger.class);
        saveSchedule.setAccessible(true);
        saveSchedule.invoke(config, newSlots, Logger.getLogger("test"));
        
        // Read the result
        String result = Files.readString(configFile.toPath());
        
        // Verify header comment preserved
        assertTrue(result.contains("# This is a header comment"), "Header comment lost");
        
        // Verify footer comment preserved
        assertTrue(result.contains("# Footer comment"), "Footer comment lost");
        
        // Verify schedule block updated
        assertTrue(result.contains("schedule:"), "schedule: key missing");
        assertTrue(result.contains("03:00"), "03:00 slot missing");
        assertTrue(result.contains("12:00"), "12:00 slot missing");
        assertTrue(result.contains("18:00"), "18:00 slot missing");
        assertTrue(result.contains("enabled: true"), "enabled state missing");
        
        // Original schedule comments should be gone (replaced)
        // But surrounding comments preserved
    }

    @Test
    void saveScheduleAppendsWhenMissing() throws Exception {
        File configFile = temp.resolve("config.yml").toFile();
        
        String original = """
            config-version: 1
            timezone: Europe/Moscow
            global-thresholds: [1800, 900]
            """;
        Files.writeString(configFile.toPath(), original);
        
        Config config = Config.load(configFile, Logger.getLogger("test"));
        
        List<Slot> newSlots = List.of(
            new Slot("03:00", LocalTime.parse("03:00"), Set.of(), true, List.of())
        );
        
        Method saveSchedule = Config.class.getDeclaredMethod("saveSchedule", List.class, Logger.class);
        saveSchedule.setAccessible(true);
        saveSchedule.invoke(config, newSlots, Logger.getLogger("test"));
        
        String result = Files.readString(configFile.toPath());
        
        assertTrue(result.contains("schedule:"), "schedule: not appended");
        assertTrue(result.contains("03:00"), "slot not appended");
    }

    @Test
    void saveScheduleEmptyList() throws Exception {
        File configFile = temp.resolve("config.yml").toFile();
        
        String original = """
            config-version: 1
            timezone: Europe/Moscow
            schedule:
              - time: "03:00"
                enabled: true
            global-thresholds: [1800, 900]
            """;
        Files.writeString(configFile.toPath(), original);
        
        Config config = Config.load(configFile, Logger.getLogger("test"));
        
        List<Slot> newSlots = List.of();
        
        Method saveSchedule = Config.class.getDeclaredMethod("saveSchedule", List.class, Logger.class);
        saveSchedule.setAccessible(true);
        saveSchedule.invoke(config, newSlots, Logger.getLogger("test"));
        
        String result = Files.readString(configFile.toPath());
        
        assertTrue(result.contains("schedule: []"), "empty schedule not written correctly");
    }
}