package ru.kotland.klrestart.config;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.logging.Logger;

/**
 * All texts from a language file (MiniMessage). No hardcoded phrases in code —
 * each message is looked up by key, placeholders are substituted at send time.
 * Templates are validated on load; on a MiniMessage error — warning + text as-is.
 */
public final class Messages {

    private final Map<String, String> templates;
    private final MiniMessage miniMessage;
    private Component prefixComponent;

    private Messages(Map<String, String> templates, MiniMessage miniMessage) {
        this.templates = templates;
        this.miniMessage = miniMessage;
    }

    public static Messages load(File file, Logger logger) {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        if (!file.exists()) {
            // Should not happen: the caller copies the language resource first.
            try {
                yaml.options().copyDefaults(true);
                yaml.save(file);
            } catch (Exception e) {
                logger.warning("Failed to create messages file " + file.getName() + ": " + e.getMessage());
            }
        }
        Map<String, String> flat = new TreeMap<>();
        flatten("", yaml, flat);
        MiniMessage mm = MiniMessage.builder().strict(false).build();
        Messages messages = new Messages(flat, mm);
        for (Map.Entry<String, String> entry : flat.entrySet()) {
            try {
                mm.deserialize(entry.getValue());
            } catch (Exception e) {
                logger.warning("MiniMessage: template '" + entry.getKey() + "' is invalid, will be sent as-is");
            }
        }
        return messages;
    }

    /** Recreate the prefix (after reload). Called on the main thread. */
    public void refreshPrefix() {
        String raw = get("prefix");
        try {
            prefixComponent = miniMessage.deserialize(raw);
        } catch (Exception e) {
            prefixComponent = null;
        }
    }

    public String get(String key) {
        return templates.getOrDefault(key, "");
    }

    public Set<String> keys() {
        return templates.keySet();
    }

    /**
     * Substitute placeholders and return a ready Component.
     * Called only at send time (no more than 1x/sec in the final countdown).
     */
    public Component build(String key, Map<String, String> values) {
        String raw = get(key);
        TagResolver.Builder builder = TagResolver.builder();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            raw = raw.replace("%" + entry.getKey() + "%", "<" + entry.getKey() + ">");
            builder.resolver(Placeholder.unparsed(entry.getKey(), entry.getValue()));
        }
        try {
            return miniMessage.deserialize(raw, builder.build());
        } catch (Exception e) {
            return Component.text(raw);
        }
    }

    public Component prefix() {
        return prefixComponent;
    }

    private static void flatten(String parent, ConfigurationSection section, Map<String, String> out) {
        for (String key : section.getKeys(false)) {
            String path = parent.isEmpty() ? key : parent + "." + key;
            ConfigurationSection child = section.getConfigurationSection(key);
            if (child != null) {
                flatten(path, child, out);
            } else {
                // Look up relative to the CURRENT section, not the full path:
                // a nested section (e.g. `states`) resolves its scalar via get(key),
                // not get("parent.key"), which would resolve against this same section.
                Object value = section.get(key);
                out.put(path, value == null ? "" : String.valueOf(value));
            }
        }
    }
}
