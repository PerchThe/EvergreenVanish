package com.minecraftcitiesnetwork.vanish.paper.spy;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.core.spy.DoubleTap;
import com.minecraftcitiesnetwork.vanish.core.spy.GameModeToggle;
import com.minecraftcitiesnetwork.vanish.core.spy.HintThrottle;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import org.bukkit.GameMode;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.jetbrains.annotations.NotNull;

/** Two quick sneak releases switch a vanished player into spectator and back. */
public final class DoubleShiftListener implements Listener {

    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final SilentChestListener silentChests;
    private final MessageContainer messages;
    private final Logger logger;
    private final Clock clock;
    private final Map<UUID, Long> lastRelease = new ConcurrentHashMap<>();
    private final Map<UUID, String> remembered = new ConcurrentHashMap<>();
    private final Map<UUID, Instant> lastHint = new ConcurrentHashMap<>();

    public DoubleShiftListener(@NotNull AtomicReference<VanishSettings> settings, @NotNull VanishedPlayers vanished,
                               @NotNull SilentChestListener silentChests, @NotNull MessageContainer messages,
                               @NotNull Logger logger, @NotNull Clock clock) {
        this.settings = settings;
        this.vanished = vanished;
        this.silentChests = silentChests;
        this.messages = messages;
        this.logger = logger;
        this.clock = clock;
    }

    @EventHandler(ignoreCancelled = true)
    public void onSneak(@NotNull PlayerToggleSneakEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        if (event.isSneaking() || !this.settings.get().invisibility().switchGamemode() || !this.vanished.isVanished(id)
                || !player.hasPermission(Permissions.SWITCH) || this.silentChests.isActive(id)) {
            return;
        }
        long now = this.clock.millis();
        Long previous = this.lastRelease.put(id, now);
        if (previous == null || !DoubleTap.isDoubleTap(previous, now)) {
            return;
        }
        this.lastRelease.remove(id);
        Optional<GameModeToggle.Switch> next = GameModeToggle.next(player.getGameMode().name(), this.remembered.get(id));
        if (next.isEmpty()) {
            return;
        }
        if (next.get().remember() == null) {
            this.remembered.remove(id);
        } else {
            this.remembered.put(id, next.get().remember());
        }
        GameMode target = GameMode.valueOf(next.get().target());
        player.setGameMode(target);
        if (target != GameMode.SPECTATOR && this.settings.get().gameplay().fly().enable()) {
            player.setAllowFlight(true);
            player.setFlying(true);
        }
        this.logger.info(player.getName() + " switched to " + target + " by double-tapping sneak.");
        Instant nowInstant = this.clock.instant();
        if (HintThrottle.shouldShow(this.lastHint.get(id), nowInstant)) {
            this.lastHint.put(id, nowInstant);
            player.sendMessage(this.messages.messageFor(MessageKeys.VANISH_SWITCHED_GAMEMODE,
                    MessageContainer.value("mode", target.name().toLowerCase(Locale.ROOT))));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onReappear(@NotNull PostPlayerShowEvent event) {
        restore(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        restore(event.getPlayer());
        this.lastRelease.remove(event.getPlayer().getUniqueId());
    }

    /** On disable: returns everyone who double-tapped into spectator back to their prior game mode. */
    public void restoreAll(@NotNull Server server) {
        for (Map.Entry<UUID, String> entry : this.remembered.entrySet()) {
            Player player = server.getPlayer(entry.getKey());
            if (player != null) {
                player.setGameMode(GameMode.valueOf(entry.getValue()));
            }
        }
        this.remembered.clear();
        this.lastRelease.clear();
    }

    private void restore(@NotNull Player player) {
        String previous = this.remembered.remove(player.getUniqueId());
        if (previous != null) {
            player.setGameMode(GameMode.valueOf(previous));
        }
    }
}
