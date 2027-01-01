package com.minecraftcitiesnetwork.vanish.paper.spy;

import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import java.time.Clock;
import org.bukkit.plugin.PluginManager;
import org.jetbrains.annotations.NotNull;

/** Registers the spy tools. */
public final class SpyTools {

    private SpyTools() {
    }

    /** Handles the plugin needs at disable time to restore players left in spectator mode. */
    public record Handles(@NotNull SilentChestListener silentChests, @NotNull DoubleShiftListener doubleShift) {
    }

    /** @return handles for {@code onDisable} cleanup and module access */
    public static @NotNull Handles register(@NotNull VanishPlugin plugin) {
        PluginManager plugins = plugin.getServer().getPluginManager();
        SilentChestListener silentChests = new SilentChestListener(plugin, plugin.settings(), plugin.vanishedPlayers(),
                plugin.silentChestSessions());
        DoubleShiftListener doubleShift = new DoubleShiftListener(plugin.settings(), plugin.vanishedPlayers(), silentChests,
                plugin.messages(), plugin.getLogger(), Clock.systemUTC());
        plugins.registerEvents(silentChests, plugin);
        plugins.registerEvents(doubleShift, plugin);
        NightVisionFeature nightVision = new NightVisionFeature(plugin.settings(), plugin.vanishedPlayers(), plugin.getServer());
        plugins.registerEvents(nightVision, plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, nightVision, NightVisionFeature.REFRESH_TICKS,
                NightVisionFeature.REFRESH_TICKS);
        return new Handles(silentChests, doubleShift);
    }
}
