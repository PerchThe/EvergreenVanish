package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.command.SetLevelResult;
import com.minecraftcitiesnetwork.vanish.core.command.SetLevelRule;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.LayerSettings;
import java.util.UUID;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.paper.LegacyPaperCommandManager;
import org.incendo.cloud.parser.standard.IntegerParser;
import org.jetbrains.annotations.NotNull;

/** {@code /vanish setlevel <level>}: the player's use level until they rejoin or Vanish reloads. */
public record SetLevelCommand(@NotNull VanishPlugin plugin) {

    private static final String LEVEL = "level";

    public void register(@NotNull LegacyPaperCommandManager<CommandSender> manager, Command.@NotNull Builder<CommandSender> root) {
        manager.command(root.literal("setlevel").required(LEVEL, IntegerParser.integerParser())
                .permission(Permissions.COMMAND_SETLEVEL)
                .senderType(Player.class)
                .handler(context -> run(context.sender(), context.<Integer>get(LEVEL))));
    }

    private void run(@NotNull Player player, int level) {
        UUID id = player.getUniqueId();
        LayerSettings layers = this.plugin.settings().get().layers();
        SetLevelResult result = SetLevelRule.check(layers.enabled(), this.plugin.vanishedPlayers().isVanished(id), level,
                layers.maxLevel(), layers.strictSetlevelPermissions(),
                candidate -> player.hasPermission(Permissions.SETLEVEL_LEVEL_PREFIX + candidate));
        MessageContainer messages = this.plugin.messages();
        player.sendMessage(switch (result) {
            case SetLevelResult.Accepted accepted -> {
                this.plugin.sessions().update(id, session -> session.withUseLevel(accepted.level()));
                this.plugin.vanishService().recheckTarget(id);
                yield messages.messageFor(MessageKeys.LEVEL_CHANGED, MessageContainer.value("level", Integer.toString(accepted.level())));
            }
            case SetLevelResult.LayersDisabled _ -> messages.messageFor(MessageKeys.LEVEL_LAYERS_DISABLED);
            case SetLevelResult.NotVanished _ -> messages.messageFor(MessageKeys.VANISH_NOT_VANISHED);
            case SetLevelResult.Invalid invalid -> messages.messageFor(MessageKeys.LEVEL_INVALID,
                    MessageContainer.value("max", Integer.toString(invalid.maxLevel())));
            case SetLevelResult.Denied denied -> messages.messageFor(MessageKeys.LEVEL_DENIED,
                    MessageContainer.value("level", Integer.toString(denied.level())));
        });
    }
}
