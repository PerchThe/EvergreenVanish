package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permission;
import org.incendo.cloud.Command;
import org.incendo.cloud.paper.LegacyPaperCommandManager;
import org.jetbrains.annotations.NotNull;

/** {@code /vanish help}: the commands the sender can run, then every declared permission. */
public record HelpCommand(@NotNull VanishPlugin plugin) {

    private record Entry(@NotNull String usage, @NotNull String permission, boolean console,
                         @NotNull String shortKey, @NotNull String longKey) {
    }

    private static final List<Entry> ENTRIES = List.of(
            new Entry("/vanish [on|off] [--silent]", Permissions.COMMAND_TOGGLE, false, MessageKeys.HELP_TOGGLE_SHORT, MessageKeys.HELP_TOGGLE_LONG),
            new Entry("/vanish [on|off] <player> [--silent]", Permissions.COMMAND_TOGGLE_OTHERS, true,
                    MessageKeys.HELP_TOGGLE_OTHERS_SHORT, MessageKeys.HELP_TOGGLE_OTHERS_LONG),
            new Entry("/vanish list", Permissions.COMMAND_LIST, true, MessageKeys.HELP_LIST_SHORT, MessageKeys.HELP_LIST_LONG),
            new Entry("/vanish help", Permissions.COMMAND_HELP, true, MessageKeys.HELP_HELP_SHORT, MessageKeys.HELP_HELP_LONG),
            new Entry("/vanish reload", Permissions.COMMAND_RELOAD, true, MessageKeys.HELP_RELOAD_SHORT, MessageKeys.HELP_RELOAD_LONG),
            new Entry("/vanish pickups", Permissions.COMMAND_PICKUPS, false, MessageKeys.HELP_PICKUPS_SHORT, MessageKeys.HELP_PICKUPS_LONG),
            new Entry("/vanish setlevel <level>", Permissions.COMMAND_SETLEVEL, false, MessageKeys.HELP_SETLEVEL_SHORT, MessageKeys.HELP_SETLEVEL_LONG));

    public void register(@NotNull LegacyPaperCommandManager<CommandSender> manager, Command.@NotNull Builder<CommandSender> root) {
        manager.command(root.literal("help").permission(Permissions.COMMAND_HELP).handler(context -> run(context.sender())));
    }

    @SuppressWarnings("UnstableApiUsage")
    private void run(@NotNull CommandSender sender) {
        MessageContainer messages = this.plugin.messages();
        boolean player = sender instanceof Player;
        sender.sendMessage(messages.messageFor(MessageKeys.HELP_HEADER));
        sender.sendMessage(messages.messageFor(MessageKeys.HELP_VERSION,
                MessageContainer.value("version", this.plugin.getPluginMeta().getVersion())));
        for (Entry entry : ENTRIES) {
            if (!sender.hasPermission(entry.permission()) || (!player && !entry.console())) {
                continue;
            }
            Component row = messages.messageFor(MessageKeys.HELP_ROW, MessageContainer.value("usage", entry.usage()),
                    MessageContainer.markup("description", messages.messageFor(entry.shortKey())));
            if (player) {
                row = row.hoverEvent(HoverEvent.showText(messages.messageFor(MessageKeys.HELP_HOVER,
                        MessageContainer.markup("description", messages.messageFor(entry.longKey())),
                        MessageContainer.value("permission", entry.permission()),
                        MessageContainer.markup("console", messages.messageFor(entry.console()
                                ? MessageKeys.HELP_CONSOLE_YES : MessageKeys.HELP_CONSOLE_NO)))));
            }
            sender.sendMessage(row);
        }
        sender.sendMessage(messages.messageFor(MessageKeys.HELP_PERMISSIONS_HEADER));
        for (Permission permission : this.plugin.getPluginMeta().getPermissions()) {
            sender.sendMessage(messages.messageFor(MessageKeys.HELP_PERMISSION_ROW,
                    MessageContainer.value("permission", permission.getName()),
                    MessageContainer.value("description", permission.getDescription())));
        }
    }
}
