package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.chat.ChatDecision;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/** The {@code require-chat-suffix} rule. Runs on a chat thread, so it reads only thread-safe state. */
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

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChat(@NotNull AsyncChatEvent event) {
        Player player = event.getPlayer();
        if (!this.vanished.isVanished(player.getUniqueId())) {
            return;
        }
        String plain = PlainTextComponentSerializer.plainText().serialize(event.message());
        switch (this.settings.get().invisibility().chatSuffixRule().decide(plain)) {
            case ChatDecision.Send send -> {
                if (!send.message().equals(plain)) {
                    event.message(Component.text(send.message()));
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
