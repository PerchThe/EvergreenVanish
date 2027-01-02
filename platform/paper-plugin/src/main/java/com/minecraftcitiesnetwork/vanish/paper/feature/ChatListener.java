package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.chat.ChatDecision;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * The {@code require-chat-suffix} rule. Listens on {@link AsyncPlayerChatEvent} at LOWEST so it
 * intercepts before legacy-event chat plugins (e.g. EvergreenChat) broadcast the message.
 */
@SuppressWarnings("deprecation")
public final class ChatListener implements Listener {

    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final MessageContainer messages;

    public ChatListener(@NotNull AtomicReference<VanishSettings> settings, @NotNull VanishedPlayers vanished,
                        @NotNull MessageContainer messages) {
        this.settings = settings;
        this.vanished = vanished;
        this.messages = messages;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onChat(@NotNull AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (!this.vanished.isVanished(player.getUniqueId())) {
            return;
        }
        // Allow vanished staff to chat freely in Staff channel without requiring the vanish suffix
        if (isInStaffChannel(player)) {
            return;
        }
        String plain = event.getMessage();
        switch (this.settings.get().invisibility().chatSuffixRule().decide(plain)) {
            case ChatDecision.Send send -> {
                if (!send.message().equals(plain)) {
                    event.setMessage(send.message());
                }
            }
            case ChatDecision.Denied _ -> {
                event.setCancelled(true);
                player.sendMessage(this.messages.messageFor(MessageKeys.RESTRICTION_CHAT_DENIED));
            }
            case ChatDecision.MissingSuffix missing -> {
                event.setCancelled(true);
                player.sendMessage(this.messages.messageFor(MessageKeys.RESTRICTION_CHAT_SUFFIX_WARNING,
                        MessageContainer.value("suffix", missing.suffix())));
                player.sendMessage(this.messages.messageFor(MessageKeys.RESTRICTION_CHAT_SUFFIX_RESEND)
                        .clickEvent(ClickEvent.suggestCommand(plain + missing.suffix())));
            }
        }
    }

    private static boolean isInStaffChannel(@NotNull Player player) {
        try {
            Plugin chat = Bukkit.getPluginManager().getPlugin("EvergreenChat");
            if (chat == null) chat = Bukkit.getPluginManager().getPlugin("PerchChat");
            if (chat == null || !chat.isEnabled()) return false;
            Method getChannelMgr = chat.getClass().getMethod("getChannelManager");
            Object mgr = getChannelMgr.invoke(chat);
            if (mgr == null) return false;
            Method getChannel = mgr.getClass().getMethod("getChannel", Player.class);
            Object ch = getChannel.invoke(mgr, player);
            if (ch instanceof String name) {
                return "staff".equalsIgnoreCase(name) || "admin".equalsIgnoreCase(name);
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
