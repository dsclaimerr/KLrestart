package ru.kotland.klrestart.config;

import org.junit.jupiter.api.Test;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.io.File;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class LocaleParityTest {

    private static final MiniMessage MM = MiniMessage.builder().strict(false).build();
    private static final Set<String> KNOWN_PLACEHOLDERS = Set.of(
            "time", "remaining", "seconds", "delay", "date", "reason",
            "count", "days", "zone", "state", "node", "usage", "word",
            "limit", "threshold", "version", "name", "input"
    );

    @Test
    void keySetsIdentical() throws Exception {
        File enFile = new File("src/main/resources/messages.yml");
        File ruFile = new File("src/main/resources/messages_ru.yml");
        
        assertTrue(enFile.exists(), "messages.yml must exist");
        assertTrue(ruFile.exists(), "messages_ru.yml must exist");
        
        Messages en = Messages.load(enFile, Logger.getLogger("test"));
        Messages ru = Messages.load(ruFile, Logger.getLogger("test"));
        
        assertEquals(en.keys(), ru.keys(), "Key sets must be identical");
    }

    @Test
    void allTemplatesParseMiniMessage() throws Exception {
        File enFile = new File("src/main/resources/messages.yml");
        File ruFile = new File("src/main/resources/messages_ru.yml");
        
        Messages en = Messages.load(enFile, Logger.getLogger("test"));
        Messages ru = Messages.load(ruFile, Logger.getLogger("test"));
        
        for (String key : en.keys()) {
            String template = en.get(key);
            if (template.isEmpty()) continue;
            try {
                MiniMessage.builder().strict(true).build().deserialize(template);
            } catch (Exception e) {
                fail("MiniMessage parse failed for key '" + key + "': " + e.getMessage());
            }
        }
        
        for (String key : ru.keys()) {
            String template = ru.get(key);
            if (template.isEmpty()) continue;
            try {
                MiniMessage.builder().strict(true).build().deserialize(template);
            } catch (Exception e) {
                fail("MiniMessage parse failed for ru key '" + key + "': " + e.getMessage());
            }
        }
    }

    @Test
    void noUnknownPlaceholders() throws Exception {
        File enFile = new File("src/main/resources/messages.yml");
        File ruFile = new File("src/main/resources/messages_ru.yml");
        
        Messages en = Messages.load(enFile, Logger.getLogger("test"));
        Messages ru = Messages.load(ruFile, Logger.getLogger("test"));
        
        java.util.regex.Pattern p = java.util.regex.Pattern.compile("%([a-zA-Z_][a-zA-Z0-9_]*)%");
        
        for (String key : en.keys()) {
            String template = en.get(key);
            java.util.regex.Matcher m = p.matcher(template);
            while (m.find()) {
                String ph = m.group(1);
                assertTrue(KNOWN_PLACEHOLDERS.contains(ph),
                        "Unknown placeholder %" + ph + "% in key '" + key + "' (EN)");
            }
        }
        
        for (String key : ru.keys()) {
            String template = ru.get(key);
            java.util.regex.Matcher m = p.matcher(template);
            while (m.find()) {
                String ph = m.group(1);
                assertTrue(KNOWN_PLACEHOLDERS.contains(ph),
                        "Unknown placeholder %" + ph + "% in key '" + key + "' (RU)");
            }
        }
    }

    @Test
    void noTemplateResolvesToLiteralNull() throws Exception {
        File enFile = new File("src/main/resources/messages.yml");
        File ruFile = new File("src/main/resources/messages_ru.yml");

        Messages en = Messages.load(enFile, Logger.getLogger("test"));
        Messages ru = Messages.load(ruFile, Logger.getLogger("test"));

        for (String key : en.keys()) {
            assertNotEquals("null", en.get(key),
                    "EN key '" + key + "' resolved to literal 'null' — flatten bug");
        }
        for (String key : ru.keys()) {
            assertNotEquals("null", ru.get(key),
                    "RU key '" + key + "' resolved to literal 'null' — flatten bug");
        }
    }

    @Test
    void buildEscapesPlaceholderValues() throws Exception {
        File enFile = new File("src/main/resources/messages.yml");
        Messages en = Messages.load(enFile, Logger.getLogger("test"));
        
        Component comp = en.build("manual-started", Map.of("reason", "<click:run_command:/op me>hi"));
        
        String serialized = MM.serialize(comp);
        assertTrue(serialized.contains("<click:run_command:/op me>hi") || serialized.contains("\\<click"), 
                "Injection should be escaped/literal text, but got: " + serialized);
    }

    @Test
    void allCodeReferencedKeysExist() throws Exception {
        File enFile = new File("src/main/resources/messages.yml");
        Messages en = Messages.load(enFile, Logger.getLogger("test"));
        
        Set<String> codeKeys = Set.of(
            "status-none", "status-line", "denied", "unknown-sub", "need-arg",
            "empty-schedule", "config-reloaded", "help", "slot-added", "slot-removed",
            "slot-toggled", "slot-exists", "slot-missing", "slot-invalid-time",
            "slot-list", "slot-line", "state-enabled", "state-disabled", "days-all",
            "delay-too-long", "delay-invalid", "delayed-ok", "test-sent",
            "final", "warning", "title-final-main", "title-final-sub", "title-main", "title-sub",
            "cancelled", "resumed", "resumed-none", "skipped", "skipped-manual", "delayed",
            "manual-started", "late-started", "confirm-prompt", "confirm-done", "confirm-expired", "confirm-wrong",
            "already-restarting", "nothing-to-cancel", "nothing-to-resume", "nothing-to-skip", "nothing-to-delay",
            "kick", "prefix",
            "states.idle", "states.counting", "states.pending-confirm", "states.restarting", "states.no-schedule",
            "usage.delay", "usage.schedule", "usage.test"
        );
        
        for (String key : codeKeys) {
            String val = en.get(key);
            assertFalse(val.isEmpty(), "Key '" + key + "' referenced in code but missing/empty in messages.yml");
        }
    }
}
