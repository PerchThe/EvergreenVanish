package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.chat.ChatDecision;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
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
}
