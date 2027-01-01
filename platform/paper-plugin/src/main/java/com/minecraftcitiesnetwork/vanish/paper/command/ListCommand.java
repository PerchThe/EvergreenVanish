package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.format.DurationText;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.paper.LegacyPaperCommandManager;
import org.jetbrains.annotations.NotNull;

/** {@code /vanish list} and {@code /vlist}. */
public record ListCommand(@NotNull VanishPlugin plugin) {

    public void register(@NotNull LegacyPaperCommandManager<CommandSender> manager, Command.@NotNull Builder<CommandSender> root,
                         Command.@NotNull Builder<CommandSender> shortcut) {
        manager.command(root.literal("list").permission(Permissions.COMMAND_LIST).handler(context -> run(context.sender())));
        manager.command(shortcut.permission(Permissions.COMMAND_LIST).handler(context -> run(context.sender())));
    }

    private void run(@NotNull CommandSender sender) {
        Set<UUID> shown = new HashSet<>();
        boolean hideInvisible = this.plugin.settings().get().layers().hideInvisibleInCommands();
        for (UUID id : this.plugin.vanishedPlayers().all()) {
            if (!hideInvisible || !(sender instanceof Player viewer) || this.plugin.checker().canSee(viewer.getUniqueId(), id)) {
                shown.add(id);
            }
        }
        this.plugin.playerNames().get().namesOf(shown)
                .thenAcceptAsync(names -> send(sender, entries(names)), this.plugin.mainThreadExecutor());
    }

    private @NotNull List<ListEntry> entries(@NotNull Map<UUID, Optional<String>> names) {
        List<ListEntry> entries = new ArrayList<>();
        for (Map.Entry<UUID, Optional<String>> name : names.entrySet()) {
            UUID id = name.getKey();
            Player online = this.plugin.getServer().getPlayer(id);
            if (online != null) {
                entries.add(new ListEntry(id, online.getName(), true, null));
            } else {
                long lastSeen = this.plugin.getServer().getOfflinePlayer(id).getLastSeen();
                entries.add(new ListEntry(id, name.getValue().orElse(id.toString()), false,
                        lastSeen > 0 ? Instant.ofEpochMilli(lastSeen) : null));
            }
        }
        return ListOrder.sorted(entries);
    }

    private void send(@NotNull CommandSender sender, @NotNull List<ListEntry> entries) {
        MessageContainer messages = this.plugin.messages();
        if (entries.isEmpty()) {
            sender.sendMessage(messages.messageFor(MessageKeys.LIST_EMPTY));
            return;
        }
        sender.sendMessage(messages.messageFor(MessageKeys.LIST_HEADER, MessageContainer.value("count", Integer.toString(entries.size()))));
        for (ListEntry entry : entries) {
            if (!(sender instanceof Player)) {
                String key = entry.online() ? MessageKeys.LIST_ROW_PLAIN : MessageKeys.LIST_ROW_PLAIN_OFFLINE;
                sender.sendMessage(messages.messageFor(key, subjectTags(entry)));
                continue;
            }
            String key = entry.online() ? MessageKeys.LIST_ROW_ONLINE : MessageKeys.LIST_ROW_OFFLINE;
            Component row = messages.messageFor(key, subjectTags(entry));
            boolean clickable = clickable(sender, entry);
            row = row.hoverEvent(HoverEvent.showText(hover(entry, clickable)));
            if (clickable) {
                row = row.clickEvent(ClickEvent.runCommand("/" + VanishCommands.ROOT + " off " + entry.name()));
            }
            sender.sendMessage(row);
        }
    }

    /** An online row carries every tag for its player; an offline row only the name. */
    private @NotNull TagResolver subjectTags(@NotNull ListEntry entry) {
        Player online = entry.online() ? this.plugin.getServer().getPlayer(entry.id()) : null;
        return online == null
                ? MessageContainer.value("player", entry.name())
                : this.plugin.messageTags().forSubject(online);
    }

    private boolean clickable(@NotNull CommandSender sender, @NotNull ListEntry entry) {
        if (!sender.hasPermission(Permissions.COMMAND_TOGGLE_OTHERS)) {
            return false;
        }
        Player target = this.plugin.getServer().getPlayer(entry.id());
        return target == null || !target.hasPermission(Permissions.TOGGLE_PROTECTED);
    }

    private @NotNull Component hover(@NotNull ListEntry entry, boolean clickable) {
        MessageContainer messages = this.plugin.messages();
        TextComponent.Builder hover = Component.text();
        hover.append(messages.messageFor(entry.online() ? MessageKeys.LIST_HOVER_ONLINE_HERE : MessageKeys.LIST_HOVER_ONLINE_ELSEWHERE));
        if (entry.lastSeen() != null) {
            String ago = DurationText.ago(Duration.between(entry.lastSeen(), Instant.now()));
            hover.append(Component.newline()).append(messages.messageFor(MessageKeys.LIST_HOVER_LAST_PLAYED, MessageContainer.value("time", ago)));
        }
        if (clickable) {
            hover.append(Component.newline()).append(messages.messageFor(MessageKeys.LIST_HOVER_CLICK));
        }
        return hover.build();
    }
}
