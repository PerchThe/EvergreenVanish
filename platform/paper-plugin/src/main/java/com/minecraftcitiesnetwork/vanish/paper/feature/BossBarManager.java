package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerHideEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageTags;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

/** Shows a clean persistent boss bar to vanished players without fighting action bars. */
public final class BossBarManager implements Listener {

    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final MessageContainer messages;
    private final MessageTags tags;
    private final Server server;
    private final Map<UUID, BossBar> activeBars = new ConcurrentHashMap<>();

    public BossBarManager(@NotNull AtomicReference<VanishSettings> settings, @NotNull VanishedPlayers vanished,
                          @NotNull MessageContainer messages, @NotNull MessageTags tags, @NotNull Server server) {
        this.settings = settings;
        this.vanished = vanished;
        this.messages = messages;
        this.tags = tags;
        this.server = server;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onVanish(@NotNull PostPlayerHideEvent event) {
        syncPlayer(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onReappear(@NotNull PostPlayerShowEvent event) {
        hide(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(@NotNull PlayerJoinEvent event) {
        syncPlayer(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        hide(event.getPlayer());
    }

    public void refreshAll() {
        boolean enabled = this.settings.get().messages().displayBossBar();
        if (!enabled) {
            clearAll();
            return;
        }
        for (Player player : this.server.getOnlinePlayers()) {
            syncPlayer(player);
        }
    }

    public void clearAll() {
        for (Map.Entry<UUID, BossBar> entry : this.activeBars.entrySet()) {
            Player player = this.server.getPlayer(entry.getKey());
            if (player != null) {
                player.hideBossBar(entry.getValue());
            }
        }
        this.activeBars.clear();
    }

    private void syncPlayer(@NotNull Player player) {
        if (!this.settings.get().messages().displayBossBar()
                || !this.vanished.isVanished(player.getUniqueId())) {
            hide(player);
            return;
        }
        Component title = this.messages.messageFor(MessageKeys.VANISH_BOSS_BAR, this.tags.forSubject(player));
        BossBar existing = this.activeBars.get(player.getUniqueId());
        if (existing != null) {
            existing.name(title);
            return;
        }
        BossBar bar = BossBar.bossBar(title, 1.0f, BossBar.Color.GREEN, BossBar.Overlay.PROGRESS);
        this.activeBars.put(player.getUniqueId(), bar);
        player.showBossBar(bar);
    }

    private void hide(@NotNull Player player) {
        BossBar bar = this.activeBars.remove(player.getUniqueId());
        if (bar != null) {
            player.hideBossBar(bar);
        }
    }
}
