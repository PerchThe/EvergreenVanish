package com.minecraftcitiesnetwork.vanish.paper.vanish;

import com.minecraftcitiesnetwork.vanish.api.VanishChange;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateStore;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The only code that changes vanish state. Every method runs on the main thread; returned futures
 * complete on the main thread once the database write has finished.
 */
public final class VanishService {

    private final VanishedPlayers vanished;
    private final VisibilityRegistry registry;
    private final VisibilityChecker checker;
    private final VanishStateStore store;
    private final VanishSteps steps;
    private final BooleanSupplier defaultItemPickups;
    private final Executor mainThread;
    private final Logger logger;

    public VanishService(@NotNull VanishedPlayers vanished, @NotNull VisibilityRegistry registry,
                         @NotNull VisibilityChecker checker, @NotNull VanishStateStore store, @NotNull VanishSteps steps,
                         @NotNull BooleanSupplier defaultItemPickups, @NotNull Executor mainThread,
                         @NotNull Logger logger) {
        this.vanished = vanished;
        this.registry = registry;
        this.checker = checker;
        this.store = store;
        this.steps = steps;
        this.defaultItemPickups = defaultItemPickups;
        this.mainThread = mainThread;
        this.logger = logger;
    }

    /** Vanishes an online player, in the order of spec section 5. */
    public @NotNull CompletableFuture<VanishChange> vanish(@NotNull UUID target, @Nullable String actorName, boolean silent) {
        if (this.vanished.isVanished(target)) {
            return done(new VanishChange.AlreadyInState());
        }
        Optional<Boolean> finalSilent = this.steps.callHideEvent(target, silent);
        if (finalSilent.isEmpty()) {
            return done(new VanishChange.Cancelled());
        }
        String name = this.steps.nameOf(target);
        if (!this.steps.callStateChangeEvent(target, name, true, actorName)) {
            return done(new VanishChange.Cancelled());
        }
        this.vanished.setVanished(target, true);
        CompletableFuture<Void> write = this.store.saveVanished(target, true, this.defaultItemPickups.getAsBoolean());
        this.steps.setVanishedMetadata(target, true);
        hideFromViewersWhoCannotSee(target, name);
        this.steps.applyVanishEffects(target);
        this.steps.notifyVanished(target, actorName, finalSilent.get());
        this.steps.callPostHide(target, finalSilent.get());
        return write.handleAsync((ignored, failure) -> {
            if (failure == null) {
                return new VanishChange.Changed();
            }
            this.logger.log(Level.SEVERE, "Could not save that " + name + " vanished; making them visible again.", failure);
            if (this.vanished.isVanished(target)) {
                revealAfterFailedSave(target);
            }
            return new VanishChange.StorageFailed();
        }, this.mainThread);
    }

    /** Makes an online vanished player visible, in the order of spec section 5. */
    public @NotNull CompletableFuture<VanishChange> reappear(@NotNull UUID target, @Nullable String actorName, boolean silent) {
        if (!this.vanished.isVanished(target)) {
            return done(new VanishChange.AlreadyInState());
        }
        Optional<Boolean> finalSilent = this.steps.callShowEvent(target, silent);
        if (finalSilent.isEmpty()) {
            return done(new VanishChange.Cancelled());
        }
        String name = this.steps.nameOf(target);
        if (!this.steps.callStateChangeEvent(target, name, false, actorName)) {
            return done(new VanishChange.Cancelled());
        }
        this.steps.setVanishedMetadata(target, false);
        showToEveryone(target);
        this.steps.applyReappearEffects(target);
        this.vanished.setVanished(target, false);
        CompletableFuture<Void> write = this.store.saveVanished(target, false, this.defaultItemPickups.getAsBoolean());
        this.steps.notifyReappeared(target, actorName);
        this.steps.callPostShow(target, finalSilent.get());
        return write.handleAsync((ignored, failure) -> {
            if (failure == null) {
                return new VanishChange.Changed();
            }
            // Staying visible is the safer failure, so the reappear stands.
            this.logger.log(Level.SEVERE, "Could not save that " + name + " reappeared.", failure);
            this.steps.notifyStorageError(target);
            return new VanishChange.StorageFailed();
        }, this.mainThread);
    }

    /** Changes an offline player's saved state only. */
    public @NotNull CompletableFuture<VanishChange> setOffline(@NotNull UUID target, @NotNull String name, boolean vanishing,
                                                               @Nullable String actorName) {
        if (this.vanished.isVanished(target) == vanishing) {
            return done(new VanishChange.AlreadyInState());
        }
        if (!this.steps.callStateChangeEvent(target, name, vanishing, actorName)) {
            return done(new VanishChange.Cancelled());
        }
        this.vanished.setVanished(target, vanishing);
        return this.store.saveVanished(target, vanishing, this.defaultItemPickups.getAsBoolean())
                .handleAsync((ignored, failure) -> {
                    if (failure == null) {
                        return new VanishChange.Changed();
                    }
                    this.logger.log(Level.SEVERE, "Could not save " + name + "'s vanish state.", failure);
                    this.vanished.setVanished(target, !vanishing);
                    return new VanishChange.StorageFailed();
                }, this.mainThread);
    }

    /** For a player who just joined, after their session and vanish state are set. */
    public void applyJoin(@NotNull UUID joining) {
        if (this.vanished.isVanished(joining)) {
            this.steps.setVanishedMetadata(joining, true);
            hideFromViewersWhoCannotSee(joining, this.steps.nameOf(joining));
        }
        for (UUID target : this.vanished.onlineVanished()) {
            if (!target.equals(joining) && !this.checker.canSee(joining, target)) {
                this.registry.hide(joining, target, this.steps.nameOf(target));
                this.steps.hide(joining, target);
            }
        }
    }

    /** After a reload: brings every online pair in line with the current levels and settings. */
    public void recheckAll() {
        for (UUID target : this.steps.onlinePlayers()) {
            recheckTarget(target);
        }
    }

    /** Brings one target's pairs in line, for example after their use level changed. */
    public void recheckTarget(@NotNull UUID target) {
        Collection<UUID> online = this.steps.onlinePlayers();
        boolean targetVanished = this.vanished.isVanished(target);
        for (UUID viewer : online) {
            if (viewer.equals(target)) {
                continue;
            }
            boolean shouldHide = targetVanished && !this.checker.canSee(viewer, target);
            boolean hidden = this.registry.isHidden(viewer, target);
            if (shouldHide && !hidden) {
                this.registry.hide(viewer, target, this.steps.nameOf(target));
                this.steps.hide(viewer, target);
            } else if (!shouldHide && hidden) {
                this.registry.show(viewer, target);
                this.steps.show(viewer, target);
            }
        }
    }

    /** On disable: shows everyone to everyone. Vanish state stays saved and is restored on the next start. */
    public void revealAllForShutdown() {
        for (Map.Entry<UUID, Set<UUID>> pair : this.registry.snapshot().entrySet()) {
            for (UUID target : pair.getValue()) {
                this.steps.show(pair.getKey(), target);
            }
        }
        for (UUID target : this.vanished.onlineVanished()) {
            this.steps.setVanishedMetadata(target, false);
            this.steps.removeTransientEffects(target);
        }
        this.registry.clear();
    }

    private void hideFromViewersWhoCannotSee(@NotNull UUID target, @NotNull String name) {
        for (UUID viewer : this.steps.onlinePlayers()) {
            if (!viewer.equals(target) && !this.checker.canSee(viewer, target)) {
                // The registry first: hidePlayer queues packets a network thread may send later.
                this.registry.hide(viewer, target, name);
                this.steps.hide(viewer, target);
            }
        }
    }

    private void showToEveryone(@NotNull UUID target) {
        for (UUID viewer : this.steps.onlinePlayers()) {
            if (this.registry.isHidden(viewer, target)) {
                this.registry.show(viewer, target);
                this.steps.show(viewer, target);
            }
        }
    }

    /** No events: a listener must not be able to keep an unsaved vanish in place. */
    private void revealAfterFailedSave(@NotNull UUID target) {
        this.vanished.setVanished(target, false);
        this.steps.setVanishedMetadata(target, false);
        showToEveryone(target);
        this.steps.applyReappearEffects(target);
        this.steps.notifyStorageError(target);
    }

    private static @NotNull CompletableFuture<VanishChange> done(@NotNull VanishChange change) {
        return CompletableFuture.completedFuture(change);
    }
}
