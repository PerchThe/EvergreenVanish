package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.destroystokyo.paper.event.player.PlayerElytraBoostEvent;
import com.destroystokyo.paper.event.player.PlayerPickupExperienceEvent;
import com.minecraftcitiesnetwork.vanish.api.event.PostPlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.core.protection.GracePeriod;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.settings.InvisibilitySettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockCanBuildEvent;
import org.bukkit.event.block.BlockReceiveGameEvent;
import org.bukkit.event.block.EntityBlockFormEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerPickupArrowEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.vehicle.VehicleEntityCollisionEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/** Spec section 7, "Protections". Every handler does nothing for a visible player. */
public final class ProtectionListener implements Listener {

    private static final Set<EntityDamageEvent.DamageCause> ENVIRONMENTAL = EnumSet.of(
            EntityDamageEvent.DamageCause.FALLING_BLOCK, EntityDamageEvent.DamageCause.FALL,
            EntityDamageEvent.DamageCause.LAVA, EntityDamageEvent.DamageCause.BLOCK_EXPLOSION,
            EntityDamageEvent.DamageCause.VOID, EntityDamageEvent.DamageCause.FIRE,
            EntityDamageEvent.DamageCause.FIRE_TICK, EntityDamageEvent.DamageCause.DROWNING,
            EntityDamageEvent.DamageCause.SUFFOCATION, EntityDamageEvent.DamageCause.LIGHTNING);
    private static final Set<Material> SCULK = EnumSet.of(Material.SCULK_SENSOR, Material.CALIBRATED_SCULK_SENSOR,
            Material.SCULK_SHRIEKER);
    private static final double PLACE_DISTANCE_SQUARED = 2;

    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final Sessions sessions;
    private final Clock clock;
    private final Map<UUID, Instant> reappearedAt = new ConcurrentHashMap<>();

    public ProtectionListener(@NotNull AtomicReference<VanishSettings> settings, @NotNull VanishedPlayers vanished,
                              @NotNull Sessions sessions, @NotNull Clock clock) {
        this.settings = settings;
        this.vanished = vanished;
        this.sessions = sessions;
        this.clock = clock;
    }

    private boolean isVanished(@NotNull Player player) {
        return this.vanished.isVanished(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDamage(@NotNull EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        InvisibilitySettings invisibility = this.settings.get().invisibility();
        if (isVanished(player) && invisibility.disableDamage()) {
            event.setCancelled(true);
            return;
        }
        Instant reappeared = this.reappearedAt.get(player.getUniqueId());
        if (reappeared != null && ENVIRONMENTAL.contains(event.getCause())
                && GracePeriod.active(reappeared, this.clock.instant(), invisibility.postReappearDamageGraceSeconds())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onReappear(@NotNull PostPlayerShowEvent event) {
        this.reappearedAt.put(event.getPlayer().getUniqueId(), this.clock.instant());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        this.reappearedAt.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onHunger(@NotNull FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player && isVanished(player)
                && this.settings.get().invisibility().disableHunger() && event.getFoodLevel() <= player.getFoodLevel()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(@NotNull EntityTargetEvent event) {
        if (event.getTarget() instanceof Player player && isVanished(player) && this.settings.get().invisibility().disableMobTarget()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBuild(@NotNull BlockCanBuildEvent event) {
        if (event.isBuildable() || !this.settings.get().invisibility().allowPlacingOnVanished()) {
            return;
        }
        Location block = event.getBlock().getLocation();
        for (Player player : event.getBlock().getWorld().getPlayers()) {
            if (!player.equals(event.getPlayer()) && isVanished(player) && player.getGameMode() != GameMode.SPECTATOR
                    && player.getLocation().distanceSquared(block) <= PLACE_DISTANCE_SQUARED) {
                event.setBuildable(true);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPhysical(@NotNull PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (event.getAction() != Action.PHYSICAL || block == null || !isVanished(event.getPlayer())) {
            return;
        }
        Material type = block.getType();
        InvisibilitySettings invisibility = this.settings.get().invisibility();
        if (type == Material.FARMLAND
                || (invisibility.disablePressurePlates() && (Tag.PRESSURE_PLATES.isTagged(type) || type == Material.TRIPWIRE))
                || (invisibility.preventSculkActivation() && SCULK.contains(type))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFrostWalker(@NotNull EntityBlockFormEvent event) {
        if (event.getEntity() instanceof Player player && isVanished(player) && event.getNewState().getType() == Material.FROSTED_ICE) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onGameEvent(@NotNull BlockReceiveGameEvent event) {
        if (event.getEntity() instanceof Player player && isVanished(player) && this.settings.get().invisibility().preventSculkActivation()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(@NotNull EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player) || !isVanished(player)) {
            return;
        }
        boolean pickups = this.sessions.get(player.getUniqueId()).map(Session::itemPickups).orElse(false);
        boolean ownInventoryLocked = this.settings.get().restrictions().preventOwnInventory()
                && !player.hasPermission(Permissions.OWN_INVENTORY_BYPASS);
        if (!pickups || ownInventoryLocked) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickupExperience(@NotNull PlayerPickupExperienceEvent event) {
        if (isVanished(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickupArrow(@NotNull PlayerPickupArrowEvent event) {
        if (isVanished(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVehicleCollision(@NotNull VehicleEntityCollisionEvent event) {
        if (event.getEntity() instanceof Player player && isVanished(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onFireworkInteract(@NotNull PlayerInteractEvent event) {
        if (event.useItemInHand() == Event.Result.DENY) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        ItemStack item = event.getItem();
        if (item == null || item.getType() != Material.FIREWORK_ROCKET || !isVanished(event.getPlayer())) {
            return;
        }
        event.setUseItemInHand(Event.Result.DENY);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onElytraBoost(@NotNull PlayerElytraBoostEvent event) {
        if (isVanished(event.getPlayer())) {
            event.setCancelled(true);
            event.setShouldConsume(false);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShootFirework(@NotNull EntityShootBowEvent event) {
        if (event.getEntity() instanceof Player player && event.getProjectile() instanceof Firework && isVanished(player)) {
            event.setCancelled(true);
            event.setConsumeItem(false);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFireworkLaunch(@NotNull ProjectileLaunchEvent event) {
        if (event.getEntity() instanceof Firework firework
                && firework.getShooter() instanceof Player player
                && isVanished(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onAdvancement(@NotNull PlayerAdvancementDoneEvent event) {
        Component message = event.message();
        // Paper leaves the message null when the server does not announce advancements.
        if (message != null && isVanished(event.getPlayer()) && this.settings.get().invisibility().hideAdvancements()) {
            event.message(null);
            event.getPlayer().sendMessage(message);
        }
    }
}
