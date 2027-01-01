package com.minecraftcitiesnetwork.vanish.paper.message;

/**
 * One constant per key in messages.yml. {@code MessageKeysTest} checks both directions.
 * No key is named {@code on}, {@code off}, {@code yes} or {@code no}: YAML reads those as booleans.
 */
public final class MessageKeys {

    public static final String COMMON_INVALID_USAGE = "common.invalid-usage";
    public static final String COMMON_NO_PERMISSION = "common.no-permission";
    public static final String COMMON_PLAYERS_ONLY = "common.players-only";
    public static final String COMMON_PLAYER_NOT_FOUND = "common.player-not-found";
    public static final String COMMON_STORAGE_ERROR = "common.storage-error";
    public static final String COMMON_RELOAD_SUCCESS = "common.reload-success";
    public static final String COMMON_RELOAD_FAILED = "common.reload-failed";
    public static final String COMMON_INTERNAL_ERROR = "common.internal-error";

    public static final String VANISH_VANISHED = "vanish.vanished";
    public static final String VANISH_ON_BY_OTHER = "vanish.on-by-other";
    public static final String VANISH_VISIBLE = "vanish.visible";
    public static final String VANISH_OFF_BY_OTHER = "vanish.off-by-other";
    public static final String VANISH_OTHER_ON = "vanish.other-on";
    public static final String VANISH_OTHER_OFF = "vanish.other-off";
    public static final String VANISH_ALREADY_VANISHED = "vanish.already-vanished";
    public static final String VANISH_NOT_VANISHED = "vanish.not-vanished";
    public static final String VANISH_ALREADY_INVISIBLE = "vanish.already-invisible";
    public static final String VANISH_ALREADY_VISIBLE = "vanish.already-visible";
    public static final String VANISH_CANNOT_TOGGLE = "vanish.cannot-toggle";
    public static final String VANISH_APPLIED_SILENT = "vanish.applied-silent";
    public static final String VANISH_REMINDER = "vanish.reminder";
    public static final String VANISH_ACTION_BAR = "vanish.action-bar";
    public static final String VANISH_BOSS_BAR = "vanish.boss-bar";
    public static final String VANISH_SWITCHED_GAMEMODE = "vanish.switched-gamemode";

    public static final String BROADCAST_VANISH = "broadcast.vanish";
    public static final String BROADCAST_REAPPEAR = "broadcast.reappear";
    public static final String BROADCAST_VANISH_STAFF = "broadcast.vanish-staff";
    public static final String BROADCAST_REAPPEAR_STAFF = "broadcast.reappear-staff";
    public static final String BROADCAST_SILENT_JOIN_STAFF = "broadcast.silent-join-staff";
    public static final String BROADCAST_SILENT_QUIT_STAFF = "broadcast.silent-quit-staff";

    public static final String LEVEL_LAYERS_DISABLED = "level.layers-disabled";
    public static final String LEVEL_INVALID = "level.invalid";
    public static final String LEVEL_DENIED = "level.denied";
    public static final String LEVEL_CHANGED = "level.changed";

    public static final String PICKUPS_ENABLED = "pickups.enabled";
    public static final String PICKUPS_DISABLED = "pickups.disabled";

    public static final String RESTRICTION_ENTITY_HIT_DENIED = "restriction.entity-hit-denied";
    public static final String RESTRICTION_BLOCK_BREAK_DENIED = "restriction.block-break-denied";
    public static final String RESTRICTION_BLOCK_PLACE_DENIED = "restriction.block-place-denied";
    public static final String RESTRICTION_BLOCK_INTERACT_DENIED = "restriction.block-interact-denied";
    public static final String RESTRICTION_INVENTORY_MODIFY_DENIED = "restriction.inventory-modify-denied";
    public static final String RESTRICTION_CREATIVE_ITEM_DENIED = "restriction.creative-item-denied";
    public static final String RESTRICTION_SPECTATOR_TELEPORT_DENIED = "restriction.spectator-teleport-denied";
    public static final String RESTRICTION_COMMAND_ACCESS_DENIED = "restriction.command-access-denied";
    public static final String RESTRICTION_CHAT_DENIED = "restriction.chat-denied";
    public static final String RESTRICTION_CHAT_SUFFIX_WARNING = "restriction.chat-suffix-warning";
    public static final String RESTRICTION_CHAT_SUFFIX_RESEND = "restriction.chat-suffix-resend";

    public static final String LIST_HEADER = "list.header";
    public static final String LIST_EMPTY = "list.empty";
    public static final String LIST_ROW_ONLINE = "list.row-online";
    public static final String LIST_ROW_OFFLINE = "list.row-offline";
    public static final String LIST_ROW_PLAIN = "list.row-plain";
    public static final String LIST_ROW_PLAIN_OFFLINE = "list.row-plain-offline";
    public static final String LIST_HOVER_ONLINE_HERE = "list.hover-online-here";
    public static final String LIST_HOVER_ONLINE_ELSEWHERE = "list.hover-online-elsewhere";
    public static final String LIST_HOVER_LAST_PLAYED = "list.hover-last-played";
    public static final String LIST_HOVER_CLICK = "list.hover-click";

    public static final String HELP_HEADER = "help.header";
    public static final String HELP_VERSION = "help.version";
    public static final String HELP_ROW = "help.row";
    public static final String HELP_HOVER = "help.hover";
    public static final String HELP_CONSOLE_YES = "help.console-yes";
    public static final String HELP_CONSOLE_NO = "help.console-no";
    public static final String HELP_PERMISSIONS_HEADER = "help.permissions-header";
    public static final String HELP_PERMISSION_ROW = "help.permission-row";
    public static final String HELP_TOGGLE_SHORT = "help.command.toggle.short";
    public static final String HELP_TOGGLE_LONG = "help.command.toggle.long";
    public static final String HELP_TOGGLE_OTHERS_SHORT = "help.command.toggle-others.short";
    public static final String HELP_TOGGLE_OTHERS_LONG = "help.command.toggle-others.long";
    public static final String HELP_LIST_SHORT = "help.command.list.short";
    public static final String HELP_LIST_LONG = "help.command.list.long";
    public static final String HELP_HELP_SHORT = "help.command.help.short";
    public static final String HELP_HELP_LONG = "help.command.help.long";
    public static final String HELP_RELOAD_SHORT = "help.command.reload.short";
    public static final String HELP_RELOAD_LONG = "help.command.reload.long";
    public static final String HELP_PICKUPS_SHORT = "help.command.pickups.short";
    public static final String HELP_PICKUPS_LONG = "help.command.pickups.long";
    public static final String HELP_SETLEVEL_SHORT = "help.command.setlevel.short";
    public static final String HELP_SETLEVEL_LONG = "help.command.setlevel.long";

    public static final String INTEGRATION_DISCORD_FAKE_QUIT = "integration.discord-fake-quit";
    public static final String INTEGRATION_DISCORD_FAKE_JOIN = "integration.discord-fake-join";
    public static final String INTEGRATION_DISGUISE_DENIED_VANISHED = "integration.disguise-denied-vanished";
    public static final String INTEGRATION_VANISH_DENIED_DISGUISED = "integration.vanish-denied-disguised";
    public static final String INTEGRATION_PLACEHOLDER_YES = "integration.placeholder-yes";
    public static final String INTEGRATION_PLACEHOLDER_NO = "integration.placeholder-no";
    public static final String INTEGRATION_PLACEHOLDER_PREFIX = "integration.placeholder-prefix";
    public static final String INTEGRATION_PLACEHOLDER_SUFFIX = "integration.placeholder-suffix";

    private MessageKeys() {
    }
}
