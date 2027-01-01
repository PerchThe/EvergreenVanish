package com.minecraftcitiesnetwork.vanish.paper.vanish;

import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.paper.settings.GameModeRule;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.jetbrains.annotations.NotNull;

/** The side effects of being vanished. Main thread only. */
public final class PlayerEffects {

    /** The no-push team, on whichever scoreboard the player is shown. */
    public static final String NO_PUSH_TEAM = "Vanished";

    /** Transient attribute modifier that zeroes the 26.3+ Locator Bar transmit range while vanished. */
    private static final NamespacedKey HIDE_WAYPOINT_KEY = new NamespacedKey("evergreenvanish", "hide_waypoint");

    private static final double MOB_TARGET_RADIUS = 64;

    private final AtomicReference<VanishSettings> settings;

    public PlayerEffects(@NotNull AtomicReference<VanishSettings> settings) {
        this.settings = settings;
    }

    public void applyVanishEffects(@NotNull Player player) {
        VanishSettings current = this.settings.get();
        allowFlightOnVanish(player);
        hideLocatorWaypoint(player);
        if (current.invisibility().disablePush()) {
            player.setCollidable(false);
            addNoPushTeam(player);
        }
        applyGameMode(player, current.gameplay().gamemode().onVanish());
        if (current.invisibility().setSleepingIgnored()) {
            player.setSleepingIgnored(true);
        }
        if (current.invisibility().disableMobTarget()) {
            clearMobTargets(player);
        }
    }

    /** At join; the team and game mode follow later, on the delays spec section 5 gives. */
    public void applyJoinEffects(@NotNull Player player) {
        if (this.settings.get().invisibility().disablePush()) {
            player.setCollidable(false);
        }
        hideLocatorWaypoint(player);
        allowFlightOnVanish(player);
        if (this.settings.get().invisibility().setSleepingIgnored()) {
            player.setSleepingIgnored(true);
        }
    }

    public void applyReappearEffects(@NotNull Player player) {
        removeTransientEffects(player);
        applyGameMode(player, this.settings.get().gameplay().gamemode().onReappear());
        handleFlightOnReappear(player);
    }

    public void removeTransientEffects(@NotNull Player player) {
        removeNoPushTeam(player);
        showLocatorWaypoint(player);
        if (!player.isCollidable()) {
            player.setCollidable(true);
        }
        player.setSleepingIgnored(false);
    }

    private static void hideLocatorWaypoint(@NotNull Player player) {
        AttributeInstance attr = player.getAttribute(Attribute.WAYPOINT_TRANSMIT_RANGE);
        if (attr == null || attr.getModifier(HIDE_WAYPOINT_KEY) != null) {
            return;
        }
        attr.addTransientModifier(new AttributeModifier(
                HIDE_WAYPOINT_KEY, -1.0, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
    }

    private static void showLocatorWaypoint(@NotNull Player player) {
        AttributeInstance attr = player.getAttribute(Attribute.WAYPOINT_TRANSMIT_RANGE);
        if (attr != null) {
            attr.removeModifier(HIDE_WAYPOINT_KEY);
        }
    }

    public void allowFlightOnVanish(@NotNull Player player) {
        if (this.settings.get().gameplay().fly().enable() && player.hasPermission(Permissions.FLY)) {
            player.setAllowFlight(true);
        }
    }

    public void applyGameMode(@NotNull Player player, @NotNull GameModeRule rule) {
        String mode = rule.forWorld(player.getWorld().getName());
        if (GameModeRule.KEEP.equals(mode)) {
            return;
        }
        if (this.settings.get().gameplay().gamemode().requirePermission() && !player.hasPermission(Permissions.GAMEMODE)) {
            return;
        }
        player.setGameMode(GameMode.valueOf(mode));
    }

    public void addNoPushTeam(@NotNull Player player) {
        Scoreboard board = player.getScoreboard();
        Team team = board.getTeam(NO_PUSH_TEAM);
        if (team == null) {
            team = board.registerNewTeam(NO_PUSH_TEAM);
            team.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.NEVER);
        }
        team.addEntry(player.getName());
    }

    public void removeNoPushTeam(@NotNull Player player) {
        Team team = player.getScoreboard().getTeam(NO_PUSH_TEAM);
        if (team != null) {
            team.removeEntry(player.getName());
        }
    }

    private void handleFlightOnReappear(@NotNull Player player) {
        GameMode mode = player.getGameMode();
        if (mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR || player.hasPermission(Permissions.KEEP_FLY)) {
            return;
        }
        if (this.settings.get().gameplay().fly().disableOnReappear()) {
            player.setFlying(false);
            player.setAllowFlight(false);
        }
    }

    private static void clearMobTargets(@NotNull Player player) {
        for (Entity entity : player.getNearbyEntities(MOB_TARGET_RADIUS, MOB_TARGET_RADIUS, MOB_TARGET_RADIUS)) {
            if (entity instanceof Mob mob && player.equals(mob.getTarget())) {
                mob.setTarget(null);
            }
        }
    }
}
