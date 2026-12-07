package ru.kotland.klrestart.notification;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import ru.kotland.klrestart.KLrestartPlugin;
import ru.kotland.klrestart.api.KLRestartWarningEvent;
import ru.kotland.klrestart.config.Config;
import ru.kotland.klrestart.util.Durations;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.time.Duration;

/**
 * Notifications: chat and title/subtitle only. Player iteration happens
 * exclusively at send time (no more than 1x/sec in the final countdown), no
 * intermediate collections. The klrestart.notify permission is checked per
 * player (no cache — LuckPerms changes apply immediately).
 */
public final class Notifier {

    /** Threshold (sec) and below — final countdown: final / title-final-* templates. */
    private static final int FINAL_BOUNDARY_SEC = 10;

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM");

    private final KLrestartPlugin plugin;

    public Notifier(KLrestartPlugin plugin) {
        this.plugin = plugin;
    }

    /** Warning on threshold (called when triggered, at most once per second). */
    public void warning(long thresholdSec, long remainingSec, ZonedDateTime target, String slotKey) {
        KLRestartWarningEvent event = new KLRestartWarningEvent(thresholdSec, slotKey, remainingSec);
        Bukkit.getPluginManager().callEvent(event);
        Config config = plugin.config();
        Map<String, String> values = warningValues(remainingSec, target);
        boolean finalPhase = thresholdSec <= FINAL_BOUNDARY_SEC;

        Component chatMsg = config.chatEnabled ? withPrefix(plugin.messages().build(finalPhase ? "final" : "warning", values)) : null;
        Title title = null;
        if (config.titleEnabled) {
            Component main = plugin.messages().build(finalPhase ? "title-final-main" : "title-main", values);
            Component sub = plugin.messages().build(finalPhase ? "title-final-sub" : "title-sub", values);
            Title.Times times = Title.Times.times(Duration.ofMillis(config.titleFadeIn * 50L), Duration.ofMillis(config.titleStay * 50L), Duration.ofMillis(config.titleFadeOut * 50L));
            title = Title.title(main, sub, times);
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.hasPermission("klrestart.notify")) continue;

            if (chatMsg != null) player.sendMessage(chatMsg);
            if (title != null) player.showTitle(title);
            if (config.soundEnabled) {
                player.playSound(player.getLocation(), config.soundName,
                        org.bukkit.SoundCategory.MASTER, (float) config.soundVolume, (float) config.soundPitch);
            }
        }
    }

    /** One-shot messages (cancelled/skipped/delayed/...). Chat only. */
    public void oneShot(String key, Map<String, String> values) {
        if (!plugin.config().chatEnabled) {
            return;
        }
        Component full = withPrefix(plugin.messages().build(key, values));
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.hasPermission("klrestart.notify")) {
                player.sendMessage(full);
            }
        }
    }

    private Map<String, String> warningValues(long remainingSec, ZonedDateTime target) {
        Map<String, String> values = new java.util.HashMap<>();
        values.put("time", target.format(TIME_FORMAT));
        values.put("date", target.format(DATE_FORMAT));
        values.put("remaining", Durations.formatRemaining(plugin.config().language, remainingSec));
        values.put("seconds", String.valueOf(remainingSec));
        values.put("reason", "");
        values.put("zone", plugin.config().zone.getId());
        values.put("state", "");
        return values;
    }

    private Component withPrefix(Component body) {
        Component prefix = plugin.messages().prefix();
        return prefix == null ? body : Component.text().append(prefix).append(body).build();
    }
}
