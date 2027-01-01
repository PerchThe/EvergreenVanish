package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Server;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.exception.ArgumentParseException;
import org.incendo.cloud.exception.CommandExecutionException;
import org.incendo.cloud.exception.InvalidCommandSenderException;
import org.incendo.cloud.exception.InvalidSyntaxException;
import org.incendo.cloud.exception.NoPermissionException;
import org.incendo.cloud.execution.ExecutionCoordinator;
import org.incendo.cloud.paper.PaperCommandManager;
import org.incendo.cloud.paper.util.sender.PaperSimpleSenderMapper;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.suggestion.Suggestion;
import org.incendo.cloud.suggestion.SuggestionProvider;
import org.jetbrains.annotations.NotNull;

/** Builds the Cloud manager and registers every command. Main thread, during onEnable. */
public final class VanishCommands {

    public static final String ROOT = "vanish";
    public static final String ROOT_ALIAS = "v";
    public static final String LIST_SHORTCUT = "vlist";

    private VanishCommands() {
    }

    @SuppressWarnings("UnstableApiUsage")
    public static void register(@NotNull VanishPlugin plugin) {
        PaperCommandManager<Source> manager = PaperCommandManager.builder(PaperSimpleSenderMapper.simpleSenderMapper())
                .executionCoordinator(ExecutionCoordinator.simpleCoordinator())
                .buildOnEnable(plugin);
        registerExceptionHandlers(manager, plugin);

        Server server = plugin.getServer();
        TargetResolver targets = new TargetResolver(
                name -> Optional.ofNullable(server.getPlayerExact(name)).map(player -> new Target.Online(player.getUniqueId(), player.getName())),
                id -> Optional.ofNullable(server.getPlayer(id)).map(player -> new Target.Online(player.getUniqueId(), player.getName())),
                plugin.playerNames()::get);
        SuggestionProvider<Source> players = playerSuggestions(plugin);
        Command.Builder<Source> root = manager.commandBuilder(ROOT, ROOT_ALIAS, "pv");

        new ToggleCommand(plugin, targets).register(manager, root, players);
        new ListCommand(plugin).register(manager, root, manager.commandBuilder(LIST_SHORTCUT));
        new HelpCommand(plugin).register(manager, root);
        new ReloadCommand(plugin).register(manager, root);
        new PickupsCommand(plugin).register(manager, root);
        new SetLevelCommand(plugin).register(manager, root);
    }

    private static void registerExceptionHandlers(@NotNull PaperCommandManager<Source> manager, @NotNull VanishPlugin plugin) {
        MessageContainer messages = plugin.messages();
        manager.exceptionController()
                .registerHandler(InvalidSyntaxException.class,
                        context -> reply(context.context().sender().source(), messages, MessageKeys.COMMON_INVALID_USAGE))
                .registerHandler(ArgumentParseException.class,
                        context -> reply(context.context().sender().source(), messages, MessageKeys.COMMON_INVALID_USAGE))
                .registerHandler(NoPermissionException.class,
                        context -> reply(context.context().sender().source(), messages, MessageKeys.COMMON_NO_PERMISSION))
                .registerHandler(InvalidCommandSenderException.class,
                        context -> reply(context.context().sender().source(), messages, MessageKeys.COMMON_PLAYERS_ONLY))
                .registerHandler(CommandExecutionException.class, context -> {
                    plugin.getLogger().log(Level.SEVERE, "A Vanish command failed.", context.exception().getCause());
                    reply(context.context().sender().source(), messages, MessageKeys.COMMON_INTERNAL_ERROR);
                });
    }

    /** Online players the sender can see, plus offline vanished players for senders who may toggle others. */
    private static @NotNull SuggestionProvider<Source> playerSuggestions(@NotNull VanishPlugin plugin) {
        return (context, input) -> {
            CommandSender sender = context.sender().source();
            List<OnlineName> online = new ArrayList<>();
            Set<UUID> onlineIds = new HashSet<>();
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                online.add(new OnlineName(player.getUniqueId(), player.getName()));
                onlineIds.add(player.getUniqueId());
            }
            Set<UUID> offlineVanished = new HashSet<>();
            if (sender.hasPermission(Permissions.COMMAND_TOGGLE_OTHERS)) {
                for (UUID id : plugin.vanishedPlayers().all()) {
                    if (!onlineIds.contains(id)) {
                        offlineVanished.add(id);
                    }
                }
            }
            return plugin.playerNames().get().namesOf(offlineVanished).thenApply(names -> {
                List<String> offlineNames = names.values().stream().flatMap(Optional::stream).toList();
                return PlayerSuggestions.names(online,
                        id -> !(sender instanceof Player viewer) || plugin.checker().canSee(viewer.getUniqueId(), id),
                        offlineNames).stream().map(Suggestion::suggestion).toList();
            });
        };
    }

    static void reply(@NotNull CommandSender sender, @NotNull MessageContainer messages, @NotNull String key) {
        sender.sendMessage(messages.messageFor(key));
    }
}
