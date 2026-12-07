package ru.kotland.klrestart.api;

import java.time.ZonedDateTime;
import java.util.Optional;

/**
 * Public API for other plugins. Registered via the Bukkit ServicesManager.
 * Example of consuming it in another plugin:
 * <pre>
 * Set&lt;ServiceReference&lt;KLRestartApi&gt;&gt; refs =
 *         Bukkit.getServicesManager().getRegistration(KLRestartApi.class);
 * if (refs != null) {
 *     KLRestartApi api = refs.iterator().next().getProvider();
 *     api.getNextRestart().ifPresent(zdt -&gt; // ...
 *     api.getTimeRemainingSeconds();
 * }
 * </pre>
 */
public interface KLRestartApi {

    /** Nearest scheduled slot (in the plugin's time zone), or empty if there is none. */
    Optional<ZonedDateTime> getNextRestart();

    /** Seconds until the nearest slot (0 if there are no slots). */
    long getTimeRemainingSeconds();

    /** Cancel the nearest slot (equivalent to /klrestart cancel). */
    void cancelNext();

    /** Skip the nearest slot (equivalent to /klrestart skip). */
    void skipNext();

    /** Delay the nearest slot by the given number of seconds (equivalent to /klrestart delay). */
    void delayNext(long seconds);

    /** Restart immediately (equivalent to /klrestart now without confirmation). */
    void restartNow();
}
