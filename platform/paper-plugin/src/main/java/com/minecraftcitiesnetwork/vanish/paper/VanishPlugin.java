package com.minecraftcitiesnetwork.vanish.paper;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.pluginInfrastructure.modules.ModuleLifecycleManager;
import com.minecraftcitiesnetwork.pluginInfrastructure.modules.ModuleLoader;
import com.minecraftcitiesnetwork.vanish.api.VanishApi;
import com.minecraftcitiesnetwork.vanish.core.compat.PacketEventsVersion;
import com.minecraftcitiesnetwork.vanish.core.join.PendingJoins;
import com.minecraftcitiesnetwork.vanish.core.packet.PlayerPositions;
import com.minecraftcitiesnetwork.vanish.core.permission.AccessResolver;
import com.minecraftcitiesnetwork.vanish.core.spy.SilentChestSessions;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityChecker;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityPolicy;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import com.minecraftcitiesnetwork.vanish.paper.command.VanishCommands;
import com.minecraftcitiesnetwork.vanish.paper.feature.BossBarManager;
import com.minecraftcitiesnetwork.vanish.paper.feature.Features;
import com.minecraftcitiesnetwork.vanish.paper.listener.ConnectionListener;
import com.minecraftcitiesnetwork.vanish.paper.listener.JoinListener;
import com.minecraftcitiesnetwork.vanish.paper.listener.QuitListener;
import com.minecraftcitiesnetwork.vanish.paper.listener.WorldChangeListener;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageTags;
import com.minecraftcitiesnetwork.vanish.paper.message.MessagesLoader;
import com.minecraftcitiesnetwork.vanish.paper.names.PlayerNames;
import com.minecraftcitiesnetwork.vanish.paper.names.ServerCachePlayerNames;
import com.minecraftcitiesnetwork.vanish.paper.packet.MarkingListener;
import com.minecraftcitiesnetwork.vanish.paper.packet.Packets;
import com.minecraftcitiesnetwork.vanish.paper.permission.LevelPermissions;
import com.minecraftcitiesnetwork.vanish.paper.reload.ReloadService;
import com.minecraftcitiesnetwork.vanish.paper.settings.LayerSettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.SettingsLoader;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import com.minecraftcitiesnetwork.vanish.paper.spy.DoubleShiftListener;
import com.minecraftcitiesnetwork.vanish.paper.spy.SilentChestController;
import com.minecraftcitiesnetwork.vanish.paper.spy.SilentChestListener;
import com.minecraftcitiesnetwork.vanish.paper.spy.SpyTools;
import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateRepository;
import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateStore;
import com.minecraftcitiesnetwork.vanish.paper.storage.sqlite.SqliteDatabase;
import com.minecraftcitiesnetwork.vanish.paper.vanish.BukkitVanishSteps;
import com.minecraftcitiesnetwork.vanish.paper.vanish.PlayerEffects;
import com.minecraftcitiesnetwork.vanish.paper.vanish.VanishApiService;
import com.minecraftcitiesnetwork.vanish.paper.vanish.VanishService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Objects;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class VanishPlugin extends JavaPlugin {

    private static final String PACKET_EVENTS = "packetevents";
    private static final long DATABASE_SHUTDOWN_SECONDS = 10;

    private final AtomicReference<VanishSettings> settings = new AtomicReference<>();
    private final MessageContainer messages = new MessageContainer();
    private final AtomicReference<PlayerNames> playerNames = new AtomicReference<>();
    private final VanishedPlayers vanishedPlayers = new VanishedPlayers();
    private final Sessions sessions = new Sessions();
    private final VisibilityRegistry registry = new VisibilityRegistry();
    private final PendingJoins pendingJoins = new PendingJoins();
    private final PlayerPositions positions = new PlayerPositions();
    private final SilentChestSessions silentChestSessions = new SilentChestSessions();
    private final VisibilityChecker checker = new VisibilityChecker(this.vanishedPlayers, this.sessions,
            () -> policyOf(this.settings.get().layers()));

    private @Nullable ExecutorService databaseExecutor;
    private @Nullable SqliteDatabase database;
    private @Nullable VanishStateStore stateStore;
    private @Nullable Executor mainThreadExecutor;
    private @Nullable VanishService vanishService;
    private @Nullable ReloadService reloadService;
    private @Nullable LevelPermissions levelPermissions;
    private @Nullable PacketListenerCommon packetListener;
    private @Nullable MarkingListener markingListener;
    private @Nullable SilentChestListener silentChestListener;
    private @Nullable DoubleShiftListener doubleShiftListener;
    private @Nullable BossBarManager bossBarManager;
    private @Nullable MessageTags messageTags;
    private @Nullable ModuleLifecycleManager<VanishPlugin> modules;

    @Override
    public void onEnable() {
        if (!packetEventsIsSupported()) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        Path dataFolder = getDataFolder().toPath();
        try {
            this.settings.set(SettingsLoader.load(dataFolder, getLogger()));
            MessagesLoader.load(dataFolder, getLogger(), this.messages);
        } catch (IOException ex) {
            getLogger().log(Level.SEVERE, "Could not load settings.yml or messages.yml; disabling.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        SqliteDatabase openedDatabase = new SqliteDatabase(dataFolder.resolve("vanish.db"), getLogger());
        this.database = openedDatabase;
        try {
            openedDatabase.migrate();
        } catch (SQLException ex) {
            getLogger().log(Level.SEVERE, "Could not migrate vanish.db; disabling.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        ExecutorService executor = Executors.newSingleThreadExecutor(Thread.ofPlatform().name("Vanish Database").factory());
        this.databaseExecutor = executor;
        VanishStateRepository store = new VanishStateRepository(openedDatabase, executor);
        this.stateStore = store;
        try {
            // Blocking once, during enable, before the server ticks: every check needs this set.
            this.vanishedPlayers.replaceAll(store.vanishedPlayers().join());
        } catch (CompletionException ex) {
            getLogger().log(Level.SEVERE, "Could not read vanished players from vanish.db; disabling.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        Executor mainThread = getServer().getScheduler().getMainThreadExecutor(this);
        this.mainThreadExecutor = mainThread;
        this.playerNames.set(ServerCachePlayerNames.forServer(getServer()));
        MessageTags tags = new MessageTags(this.sessions, () -> getServer().getTPS()[0], getLogger());
        this.messageTags = tags;

        PlayerEffects effects = new PlayerEffects(this.settings);
        VanishService service = new VanishService(this.vanishedPlayers, this.registry, this.checker, store,
                new BukkitVanishSteps(this, getServer(), effects, this.messages, tags),
                () -> this.settings.get().invisibility().defaultItemPickups(), mainThread, getLogger());
        this.vanishService = service;
        LevelPermissions levels = new LevelPermissions(getServer().getPluginManager());
        levels.update(this.settings.get().layers().maxLevel());
        this.levelPermissions = levels;
        this.reloadService = new ReloadService(() -> SettingsLoader.load(dataFolder, getLogger()),
                () -> MessagesLoader.read(dataFolder, getLogger()), this.settings, this.messages,
                this::applyReload, executor, mainThread, getLogger(), System::nanoTime);

        JoinListener joinListener = new JoinListener(this, this.settings, this.pendingJoins, this.sessions,
                this.vanishedPlayers, this.registry, this.checker, service, store, effects, this.messages, tags, getLogger());
        getServer().getPluginManager().registerEvents(new ConnectionListener(store, this.pendingJoins, this.settings, getLogger()), this);
        getServer().getPluginManager().registerEvents(joinListener, this);
        getServer().getPluginManager().registerEvents(new QuitListener(this, this.settings, this.sessions,
                this.vanishedPlayers, this.registry, this.checker, service, effects, this.messages, tags), this);
        getServer().getPluginManager().registerEvents(new WorldChangeListener(this, this.settings,
                this.vanishedPlayers, service, effects), this);

        // Players already online after /reload or a plugin manager: sessions first, then visibility.
        for (Player player : getServer().getOnlinePlayers()) {
            joinListener.adopt(player);
        }
        VanishCommands.register(this);
        Features.register(this);
        BossBarManager barManager = new BossBarManager(this.settings, this.vanishedPlayers, this.messages, tags, getServer());
        this.bossBarManager = barManager;
        getServer().getPluginManager().registerEvents(barManager, this);
        barManager.refreshAll();
        Packets.Handles packetHandles = Packets.register(this);
        this.packetListener = packetHandles.listener();
        this.markingListener = packetHandles.marking();
        SpyTools.Handles spyHandles = SpyTools.register(this);
        this.silentChestListener = spyHandles.silentChests();
        this.doubleShiftListener = spyHandles.doubleShift();

        getServer().getServicesManager().register(VanishApi.class, new VanishApiService(this.vanishedPlayers,
                this.checker, this.sessions, service, id -> getServer().getPlayer(id) != null, this.playerNames::get,
                mainThread, getServer()::isPrimaryThread), this, ServicePriority.Normal);
        startModules(dataFolder.resolve("modules"));
    }

    /** Last in enable: modules use the host interfaces, which are all ready by now. */
    private void startModules(@NotNull Path moduleDir) {
        try {
            Files.createDirectories(moduleDir);
            ModuleLifecycleManager<VanishPlugin> manager = new ModuleLifecycleManager<>(this, new ModuleLoader(moduleDir));
            this.modules = manager;
            manager.start();
        } catch (IOException ex) {
            // Vanish works without its modules; a broken modules folder must not disable it.
            getLogger().log(Level.SEVERE, "Could not load modules from " + moduleDir + ".", ex);
        }
    }

    @Override
    public void onDisable() {
        // Every teardown step is isolated so one error can never leave behind a bossbar, spectator mode, or packet filter.
        if (this.modules != null) {
            ModuleLifecycleManager<VanishPlugin> activeModules = this.modules;
            this.modules = null;
            runQuietly("stopping modules", activeModules::stop);
        }
        if (this.packetListener != null) {
            PacketListenerCommon listener = this.packetListener;
            this.packetListener = null;
            runQuietly("unregistering packet listener",
                    () -> PacketEvents.getAPI().getEventManager().unregisterListener(listener));
        }
        if (this.markingListener != null) {
            MarkingListener marking = this.markingListener;
            this.markingListener = null;
            runQuietly("restoring spectator marks", marking::restoreAll);
        }
        runQuietly("unregistering services", () -> getServer().getServicesManager().unregisterAll(this));
        if (this.silentChestListener != null) {
            SilentChestListener silentChests = this.silentChestListener;
            this.silentChestListener = null;
            runQuietly("restoring silent-chest spectators", silentChests::restoreAll);
        }
        if (this.doubleShiftListener != null) {
            DoubleShiftListener doubleShift = this.doubleShiftListener;
            this.doubleShiftListener = null;
            runQuietly("restoring double-shift spectators", () -> doubleShift.restoreAll(getServer()));
        }
        if (this.bossBarManager != null) {
            BossBarManager barManager = this.bossBarManager;
            this.bossBarManager = null;
            runQuietly("clearing vanish boss bars", barManager::clearAll);
        }
        if (this.vanishService != null) {
            VanishService service = this.vanishService;
            this.vanishService = null;
            runQuietly("revealing vanished players for shutdown", service::revealAllForShutdown);
        }
        if (this.levelPermissions != null) {
            LevelPermissions perms = this.levelPermissions;
            this.levelPermissions = null;
            runQuietly("removing level permissions", perms::removeAll);
        }
        ExecutorService executor = this.databaseExecutor;
        if (executor != null) {
            // shutdown, not shutdownNow: queued writes hold vanish state, and dropping them would
            // reveal players on the next start.
            executor.shutdown();
            try {
                if (!executor.awaitTermination(DATABASE_SHUTDOWN_SECONDS, TimeUnit.SECONDS)) {
                    getLogger().severe("Vanish's database writes did not finish within "
                            + DATABASE_SHUTDOWN_SECONDS + " seconds; some vanish states may be lost.");
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                getLogger().log(Level.SEVERE, "Interrupted while waiting for database writes.", ex);
            }
        }
        if (this.database != null) {
            SqliteDatabase db = this.database;
            this.database = null;
            runQuietly("closing vanish database", db::close);
        }
    }

    private void runQuietly(@NotNull String step, @NotNull Runnable action) {
        try {
            action.run();
        } catch (Throwable ex) {
            getLogger().log(Level.WARNING, "Error while " + step + ".", ex);
        }
    }

    /** Runs on the main thread after a reload swapped settings and messages. */
    private void applyReload() {
        VanishSettings current = this.settings.get();
        Objects.requireNonNull(this.levelPermissions).update(current.layers().maxLevel());
        for (Player player : getServer().getOnlinePlayers()) {
            this.sessions.update(player.getUniqueId(), session -> new Session(
                    AccessResolver.resolve(player::hasPermission, current.layers().enabled(), current.layers().maxLevel()),
                    session.itemPickups()));
        }
        Objects.requireNonNull(this.vanishService).recheckAll();
        if (this.bossBarManager != null) {
            this.bossBarManager.refreshAll();
        }
    }

    private static @NotNull VisibilityPolicy policyOf(@NotNull LayerSettings layers) {
        return new VisibilityPolicy(layers.enabled(), layers.seePermissionEnabled());
    }

    private boolean packetEventsIsSupported() {
        Plugin packetEvents = getServer().getPluginManager().getPlugin(PACKET_EVENTS);
        String version = packetEvents == null ? "none" : packetEvents.getPluginMeta().getVersion();
        if (PacketEventsVersion.isSupported(version)) {
            return true;
        }
        getLogger().severe("Vanish needs PacketEvents " + PacketEventsVersion.MINIMUM
                + " or later, but found " + version + "; disabling.");
        return false;
    }

    public @NotNull AtomicReference<VanishSettings> settings() {
        return this.settings;
    }

    public @NotNull MessageContainer messages() {
        return this.messages;
    }

    /** Every tag for a message about an online player; modules add their own tags through it. */
    public @NotNull MessageTags messageTags() {
        return Objects.requireNonNull(this.messageTags, "Vanish is not enabled");
    }

    public @NotNull AtomicReference<PlayerNames> playerNames() {
        return this.playerNames;
    }

    public @NotNull VanishedPlayers vanishedPlayers() {
        return this.vanishedPlayers;
    }

    /** The host interface a module uses to take over silent chests. */
    public @NotNull SilentChestController silentChests() {
        return Objects.requireNonNull(this.silentChestListener, "Vanish is not enabled");
    }

    public @NotNull SilentChestSessions silentChestSessions() {
        return this.silentChestSessions;
    }

    public @NotNull PlayerPositions positions() {
        return this.positions;
    }

    public @NotNull VisibilityRegistry registry() {
        return this.registry;
    }

    public @NotNull Sessions sessions() {
        return this.sessions;
    }

    public @NotNull VisibilityChecker checker() {
        return this.checker;
    }

    public @NotNull VanishService vanishService() {
        return Objects.requireNonNull(this.vanishService, "Vanish is not enabled");
    }

    public @NotNull ReloadService reloadService() {
        return Objects.requireNonNull(this.reloadService, "Vanish is not enabled");
    }

    public @NotNull VanishStateStore stateStore() {
        return Objects.requireNonNull(this.stateStore, "Vanish is not enabled");
    }

    public @NotNull Executor mainThreadExecutor() {
        return Objects.requireNonNull(this.mainThreadExecutor, "Vanish is not enabled");
    }
}
