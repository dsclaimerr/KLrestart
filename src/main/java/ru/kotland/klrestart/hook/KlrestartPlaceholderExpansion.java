package ru.kotland.klrestart.hook;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import ru.kotland.klrestart.KLrestartPlugin;
import ru.kotland.klrestart.util.Durations;

import java.time.format.DateTimeFormatter;

public final class KlrestartPlaceholderExpansion extends PlaceholderExpansion {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final KLrestartPlugin plugin;

    public KlrestartPlaceholderExpansion(KLrestartPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "klrestart";
    }

    @Override
    public @NotNull String getAuthor() {
        return "KOTLAND";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (params.equalsIgnoreCase("next")) {
            return plugin.orchestrator().nextRestart()
                    .map(zdt -> zdt.format(TIME_FORMAT))
                    .orElse("");
        }
        if (params.equalsIgnoreCase("next_remaining")) {
            long sec = plugin.orchestrator().timeRemainingSec();
            return sec > 0 ? Durations.formatRemaining(plugin.config().language, sec) : "";
        }
        if (params.equalsIgnoreCase("next_seconds")) {
            long sec = plugin.orchestrator().timeRemainingSec();
            return String.valueOf(sec);
        }
        if (params.equalsIgnoreCase("status")) {
            return plugin.messages().get(plugin.orchestrator().stateLabelKey());
        }
        return null;
    }
}
