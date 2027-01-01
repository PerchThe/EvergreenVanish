package com.minecraftcitiesnetwork.vanish.paper.command;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.api.VanishChange;
import com.minecraftcitiesnetwork.vanish.core.command.ToggleAccess;
import com.minecraftcitiesnetwork.vanish.core.command.ToggleCheck;
import com.minecraftcitiesnetwork.vanish.core.permission.AccessResolver;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.paper.VanishPlugin;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.LayerSettings;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.paper.LegacyPaperCommandManager;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.permission.PredicatePermission;
import org.incendo.cloud.suggestion.SuggestionProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** {@code /vanish}, {@code /vanish <player>}, and {@code /vanish on|off [player] [--silent]}. */
public record ToggleCommand(@NotNull VanishPlugin plugin, @NotNull TargetResolver targets) {

    private static final String PLAYER = "player";
    private static final String SILENT = "silent";

    public void register(@NotNull LegacyPaperCommandManager<CommandSender> manager, Command.@NotNull Builder<CommandSender> root,
                         @NotNull SuggestionProvider<CommandSender> players) {
        PredicatePermission<CommandSender> mayVanish = PredicatePermission.of(this::mayVanish);
        manager.command(root.permission(mayVanish)
                .senderType(Player.class)
                .handler(context -> toggleSelf(context.sender(), null, false)));
        manager.command(root.required(PLAYER, StringParser.stringParser(), players)
                .permission(Permissions.COMMAND_TOGGLE_OTHERS)
                .handler(context -> toggleOther(context.sender(), context.get(PLAYER), null, false)));
        for (boolean vanishing : new boolean[] {true, false}) {
            manager.command(root.literal(vanishing ? "on" : "off")
                    .optional(PLAYER, StringParser.greedyFlagYieldingStringParser(), players)
                    .flag(manager.flagBuilder(SILENT).withAliases("s").withPermission(Permissions.COMMAND_TOGGLE_SILENT))
                    .permission(mayVanish)
                    .handler(context -> {
                        boolean silent = context.flags().isPresent(SILENT);
                        CommandSender sender = context.sender();
                        // The flag-yielding parser reports an empty player when a flag follows straight on.
                        Optional<String> player = context.<String>optional(PLAYER).map(String::strip).filter(name -> !name.isEmpty());
                        if (player.isPresent()) {
                            if (!sender.hasPermission(Permissions.COMMAND_TOGGLE_OTHERS)) {
                                VanishCommands.reply(sender, messages(), MessageKeys.COMMON_NO_PERMISSION);
                                return;
                            }
                            toggleOther(sender, player.get(), vanishing, silent);
                        } else if (sender instanceof Player self) {
                            toggleSelf(self, vanishing, silent);
                        } else {
                            VanishCommands.reply(sender, messages(), MessageKeys.COMMON_PLAYERS_ONLY);
                        }
                    }));
        }
    }

    private boolean mayVanish(@NotNull CommandSender sender) {
        LayerSettings layers = this.plugin.settings().get().layers();
        return AccessResolver.resolve(sender::hasPermission, layers.enabled(), layers.maxLevel()).mayVanish();
    }

    /** @param forced true to vanish, false to reappear, null to toggle */
    private void toggleSelf(@NotNull Player player, @Nullable Boolean forced, boolean silent) {
        UUID id = player.getUniqueId();
        boolean vanishing = forced != null ? forced : !this.plugin.vanishedPlayers().isVanished(id);
        CompletableFuture<VanishChange> change = vanishing
                ? this.plugin.vanishService().vanish(id, null, silent)
                : this.plugin.vanishService().reappear(id, null, silent);
        change.thenAccept(result -> {
            ToggleReplies.self(result, vanishing).ifPresent(key ->
                    player.sendMessage(messages().messageFor(key, this.plugin.messageTags().forSubject(player))));
        });
    }

    private void toggleOther(@NotNull CommandSender sender, @NotNull String input, @Nullable Boolean forced, boolean silent) {
        this.targets.resolve(input).thenAcceptAsync(target -> applyToOther(sender, target, forced, silent),
                this.plugin.mainThreadExecutor());
    }

    private void applyToOther(@NotNull CommandSender sender, @NotNull Target target, @Nullable Boolean forced, boolean silent) {
        switch (target) {
            case Target.Unknown unknown -> notFound(sender, unknown.input());
            case Target.Online online -> {
                Player targetPlayer = this.plugin.getServer().getPlayer(online.id());
                if (targetPlayer == null) {
                    applyToOther(sender, new Target.Offline(online.id(), online.name()), forced, silent);
                    return;
                }
                if (sender instanceof Player self && self.getUniqueId().equals(online.id())) {
                    toggleSelf(self, forced, silent);
                    return;
                }
                ToggleAccess access = check(sender, online.id(), targetPlayer.hasPermission(Permissions.TOGGLE_PROTECTED));
                switch (access) {
                    case ToggleAccess.Hidden _ -> notFound(sender, online.name());
                    case ToggleAccess.Protected _ -> sender.sendMessage(messages().messageFor(MessageKeys.VANISH_CANNOT_TOGGLE,
                            this.plugin.messageTags().forSubject(targetPlayer)));
                    case ToggleAccess.Allowed _ -> {
                        boolean vanishing = forced != null ? forced : !this.plugin.vanishedPlayers().isVanished(online.id());
                        CompletableFuture<VanishChange> change = vanishing
                                ? this.plugin.vanishService().vanish(online.id(), sender.getName(), silent)
                                : this.plugin.vanishService().reappear(online.id(), sender.getName(), silent);
                        change.thenAccept(result -> replyToActor(sender, result, vanishing, online.id(), online.name()));
                    }
                }
            }
            case Target.Offline offline -> {
                // An offline player's permissions are unknown, so protection cannot apply to them.
                if (check(sender, offline.id(), false) instanceof ToggleAccess.Hidden) {
                    notFound(sender, offline.name());
                    return;
                }
                boolean vanishing = forced != null ? forced : !this.plugin.vanishedPlayers().isVanished(offline.id());
                this.plugin.vanishService().setOffline(offline.id(), offline.name(), vanishing, sender.getName())
                        .thenAccept(result -> replyToActor(sender, result, vanishing, offline.id(), offline.name()));
            }
        }
    }

    private @NotNull ToggleAccess check(@NotNull CommandSender sender, @NotNull UUID target, boolean targetProtected) {
        boolean console = sender instanceof ConsoleCommandSender;
        boolean self = sender instanceof Player player && player.getUniqueId().equals(target);
        boolean canSee = !(sender instanceof Player player) || this.plugin.checker().canSee(player.getUniqueId(), target);
        boolean hideInvisible = this.plugin.settings().get().layers().hideInvisibleInCommands();
        return ToggleCheck.check(console, self, targetProtected, hideInvisible, canSee);
    }

    /** Main thread: the change's future completes there. */
    private void replyToActor(@NotNull CommandSender sender, @NotNull VanishChange result, boolean vanishing,
                              @NotNull UUID target, @NotNull String name) {
        ToggleReplies.actor(result, vanishing).ifPresent(key -> {
            Player online = this.plugin.getServer().getPlayer(target);
            sender.sendMessage(messages().messageFor(key, online == null
                    ? MessageContainer.value("player", name)
                    : this.plugin.messageTags().forSubject(online)));
        });
    }

    private void notFound(@NotNull CommandSender sender, @NotNull String name) {
        sender.sendMessage(messages().messageFor(MessageKeys.COMMON_PLAYER_NOT_FOUND, MessageContainer.value("player", name)));
    }

    private @NotNull MessageContainer messages() {
        return this.plugin.messages();
    }
}
