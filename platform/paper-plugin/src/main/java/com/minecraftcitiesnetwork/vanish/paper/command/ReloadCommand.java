package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.reload.ReloadResult;
import org.bukkit.command.CommandSender;
import org.incendo.cloud.Command;
import org.incendo.cloud.paper.LegacyPaperCommandManager;
import org.jetbrains.annotations.NotNull;

/** {@code /vanish reload} and {@code /vanish rl}. */
public record ReloadCommand(@NotNull VanishPlugin plugin) {

    public void register(@NotNull LegacyPaperCommandManager<CommandSender> manager, Command.@NotNull Builder<CommandSender> root) {
        manager.command(root.literal("reload", "rl").permission(Permissions.COMMAND_RELOAD)
                .handler(context -> run(context.sender())));
    }

    private void run(@NotNull CommandSender sender) {
        MessageContainer messages = this.plugin.messages();
        this.plugin.reloadService().reload().thenAccept(result -> sender.sendMessage(switch (result) {
            case ReloadResult.Reloaded reloaded -> messages.messageFor(MessageKeys.COMMON_RELOAD_SUCCESS,
                    MessageContainer.value("time", Long.toString(reloaded.millis())));
            case ReloadResult.Failed _ -> messages.messageFor(MessageKeys.COMMON_RELOAD_FAILED);
        }));
    }
}
