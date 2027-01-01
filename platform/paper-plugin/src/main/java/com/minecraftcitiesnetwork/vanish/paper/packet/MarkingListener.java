package com.minecraftcitiesnetwork.vanish.paper.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * Vanishing and reappearing send no tab-list update by themselves, so one tick later each viewer who can
 * see the player gets their real game mode. {@link SpectatorMarkFilter} rewrites it while they are vanished.
 */
public final class MarkingListener implements Listener {

    private final Plugin plugin;
    private final AtomicReference<VanishSettings> settings;
    private final VisibilityChecker checker;
    private final VanishedPlayers vanished;

    public MarkingListener(@NotNull Plugin plugin, @NotNull AtomicReference<VanishSettings> settings,
                           @NotNull VisibilityChecker checker, @NotNull VanishedPlayers vanished) {
        this.plugin = plugin;
        this.settings = settings;
        this.checker = checker;
        this.vanished = vanished;
    }

    /** On disable (after packet filter removal): sends real game modes so nobody stays a floating head. */
    public void restoreAll() {
        for (UUID target : this.vanished.onlineVanished()) {
            refresh(target);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onVanish(@NotNull PostPlayerHideEvent event) {
        refreshLater(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onReappear(@NotNull PostPlayerShowEvent event) {
        refreshLater(event.getPlayer().getUniqueId());
    }

    private void refreshLater(@NotNull UUID target) {
        if (!this.settings.get().invisibility().markAsSpectators()) {
            return;
        }
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> refresh(target), 1L);
    }

    private void refresh(@NotNull UUID target) {
        Player player = this.plugin.getServer().getPlayer(target);
        if (player == null) {
            return;
        }
        WrapperPlayServerPlayerInfoUpdate.PlayerInfo entry =
                new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(new UserProfile(target, player.getName()));
        entry.setGameMode(GameMode.valueOf(player.getGameMode().name()));
        for (Player viewer : this.plugin.getServer().getOnlinePlayers()) {
            if (!viewer.equals(player) && this.checker.canSee(viewer.getUniqueId(), target)) {
                // A normal send, not a silent one, so SpectatorMarkFilter sees it.
                PacketEvents.getAPI().getPlayerManager().sendPacket(viewer,
                        new WrapperPlayServerPlayerInfoUpdate(WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_GAME_MODE, entry));
            }
        }
    }
}
