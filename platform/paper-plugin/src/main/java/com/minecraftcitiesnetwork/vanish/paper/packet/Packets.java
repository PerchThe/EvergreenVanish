package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import java.util.List;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Registers the position listener and the one PacketEvents listener. */
public final class Packets {

    private Packets() {
    }

    /** Handles the plugin needs at disable time to unregister packets and clear spectator marks. */
    public record Handles(@NotNull PacketListenerCommon listener, @NotNull MarkingListener marking) {
    }

    /** @return handles for {@code onDisable} cleanup */
    public static @NotNull Handles register(@NotNull VanishPlugin plugin) {
        SuggestionPacketFilter suggestions = new SuggestionPacketFilter(plugin.registry(), plugin.settings());
        PositionListener positionListener = new PositionListener(plugin.positions(), plugin.vanishedPlayers(), suggestions);
        plugin.getServer().getPluginManager().registerEvents(positionListener, plugin);
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            positionListener.record(player);
        }
        MarkingListener marking = new MarkingListener(plugin, plugin.settings(), plugin.checker(), plugin.vanishedPlayers());
        plugin.getServer().getPluginManager().registerEvents(marking, plugin);
        PacketGate gate = new PacketGate(plugin.registry(), plugin.vanishedPlayers()::anyOnlineVanished, List.of(
                new EntityPacketFilter(plugin.registry()),
                new PlayerInfoFilter(plugin.registry()),
                new SpectatorMarkFilter(plugin.vanishedPlayers(), plugin.checker(), plugin.silentChestSessions(), plugin.settings()),
                suggestions,
                new TeamPacketFilter(plugin.registry()),
                new SoundFilter(plugin.registry(), plugin.positions()),
                new ParticleFilter(plugin.registry(), plugin.positions()),
                new SleepMessageFilter(plugin.registry(), plugin.positions(), plugin.settings())),
                suggestions, plugin.getLogger());
        PacketListenerCommon listener = PacketEvents.getAPI().getEventManager()
                .registerListener(gate, PacketListenerPriority.HIGH);
        return new Handles(listener, marking);
    }
}
