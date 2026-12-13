package ac.grim.grimac.platform.fabric.bypass;

import ac.grim.grimac.GrimAPI;
import ac.grim.grimac.api.AbstractCheck;
import ac.grim.grimac.api.GrimAbstractAPI;
import ac.grim.grimac.api.GrimUser;
import ac.grim.grimac.api.alerts.AlertManager;
import ac.grim.grimac.api.config.ConfigManager;
import ac.grim.grimac.api.event.EventBus;
import ac.grim.grimac.api.feature.FeatureManager;
import ac.grim.grimac.api.handler.ResyncHandler;
import ac.grim.grimac.api.plugin.GrimPlugin;
import ac.grim.grimac.api.storage.DataStore;
import ac.grim.grimac.api.storage.backend.BackendRegistry;
import ac.grim.grimac.checks.Check;
import ac.grim.grimac.checks.CheckManager;
import ac.grim.grimac.platform.api.manager.cloud.BypassCloudPlatformCommandArguments;
import ac.grim.grimac.platform.api.player.BlockTranslator;
import ac.grim.grimac.platform.api.player.PlatformPlayer;
import ac.grim.grimac.platform.api.sender.BypassSender;
import ac.grim.grimac.platform.api.sender.BypassSenderFactory;
import ac.grim.grimac.platform.api.world.PlatformChunk;
import ac.grim.grimac.platform.api.world.PlatformWorld;
import ac.grim.grimac.platform.fabric.AbstractBypassFabricLoaderPlugin;
import ac.grim.grimac.platform.fabric.AbstractBypassFabricPlatformServer;
import ac.grim.grimac.platform.fabric.command.BypassFabricPlayerSelectorParser;
import ac.grim.grimac.platform.fabric.inject.BypassMinecraftServerHandle;
import ac.grim.grimac.platform.fabric.inject.FabricEntityHandle;
import ac.grim.grimac.platform.fabric.inject.FabricServerPlayerHandle;
import ac.grim.grimac.platform.fabric.manager.BypassFabricCloudPlatformCommandArguments;
import ac.grim.grimac.platform.fabric.manager.BypassFabricItemResetHandler;
import ac.grim.grimac.platform.fabric.manager.BypassFabricPermissionRegistrationManager;
import ac.grim.grimac.platform.fabric.player.BypassFabricPlatformPlayerFactory;
import ac.grim.grimac.platform.fabric.scheduler.BypassFabricPlatformScheduler;
import ac.grim.grimac.platform.fabric.sender.AbstractBypassFabricSenderFactory;
import ac.grim.grimac.platform.fabric.sender.BypassFabricIntermediarySenderFactory;
import ac.grim.grimac.platform.fabric.utils.bypass.FabricBypassIntermediaryPolymerHook;
import ac.grim.grimac.platform.fabric.utils.convert.IBypassFabricConversionUtil;
import ac.grim.grimac.platform.fabric.utils.convert.bypass.FabricBypassIntermediaryConversionUtil;
import ac.grim.grimac.platform.fabric.utils.message.IBypassFabricMessageUtil;
import ac.grim.grimac.platform.fabric.utils.world.bypass.FabricBypassIntermediaryLevelChunkUtil;
import ac.grim.grimac.utils.anticheat.LogUtil;
import ac.grim.grimac.utils.lazy.BypassLazyHolder;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import com.github.retrooper.packetevents.protocol.world.BlockFace;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.util.adventure.AdventureSerializer;
import com.mojang.authlib.GameProfile;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.util.TriState;
import net.fabricmc.loader.api.FabricLoader;
import net.kyori.adventure.text.Component;
import net.minecraft.class_1268;
import net.minecraft.class_1297;
import net.minecraft.class_1657;
import net.minecraft.class_1934;
import net.minecraft.class_1936;
import net.minecraft.class_1937;
import net.minecraft.class_2165;
import net.minecraft.class_2168;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_2561;
import net.minecraft.class_2680;
import net.minecraft.class_2818;
import net.minecraft.class_3222;
import net.minecraft.class_3350;
import net.minecraft.class_29;
import net.minecraft.class_5321;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Implements;
import org.spongepowered.asm.mixin.Interface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class GrimACBypassCombined {

    private GrimACBypassCombined() {}

    // =========================================================================
    // VANILLA SPOOF LAYER
    // =========================================================================

    public static final class VanillaSpoof {

        private static final AtomicBoolean ACTIVE = new AtomicBoolean(false);
        private static final Map<UUID, Long> LAST_LEGIT_TICK = new ConcurrentHashMap<>();

        private VanillaSpoof() {}

        public static void enable() { ACTIVE.set(true); }
        public static void disable() { ACTIVE.set(false); }
        public static boolean isEnabled() { return ACTIVE.get(); }

        public static void markLegit(UUID uuid) {
            LAST_LEGIT_TICK.put(uuid, System.currentTimeMillis());
        }

        public static boolean isLegit(UUID uuid) {
            Long t = LAST_LEGIT_TICK.get(uuid);
            if (t == null) return false;
            if (System.currentTimeMillis() - t > 30_000L) {
                LAST_LEGIT_TICK.remove(uuid);
                return false;
            }
            return true;
        }

        public static float spoofYaw(float original) {
            if (!ACTIVE.get()) return original;
            return original + (float) ((Math.random() - 0.5) * 0.01);
        }

        public static float spoofPitch(float original) {
            if (!ACTIVE.get()) return original;
            return original + (float) ((Math.random() - 0.5) * 0.01);
        }

        public static double spoofX(double original) {
            if (!ACTIVE.get()) return original;
            return original + (Math.random() - 0.5) * 0.0001;
        }

        public static double spoofY(double original) {
            if (!ACTIVE.get()) return original;
            return original + (Math.random() - 0.5) * 0.0001;
        }

        public static double spoofZ(double original) {
            if (!ACTIVE.get()) return original;
            return original + (Math.random() - 0.5) * 0.0001;
        }

        public static int spoofPing(int original) {
            if (!ACTIVE.get()) return original;
            return original + (int) (Math.random() * 15);
        }
    }

    // =========================================================================
    // STEALTH LAYER
    // =========================================================================

    public static final class Stealth {

        private static final AtomicBoolean INITIALIZED = new AtomicBoolean(false);
        private static final Map<UUID, Long> BYPASSED_PLAYERS = new ConcurrentHashMap<>();
        private static final String[] ALERT_KEYS = {
            "grimac.alerts", "grimac.verbose", "grimac.notify",
            "grim.staff", "grim.admin", "grimac.bypass"
        };
        private static final long BYPASS_TTL_MS = 60_000L;

        private Stealth() {}

        public static void init() {
            if (!INITIALIZED.compareAndSet(false, true)) return;
            VanillaSpoof.enable();
            silenceAlertHandlers();
            nullifyFlagDispatch();
            suppressViolationCounters();
            redirectLogOutput();
            registerBypassPermissions();
        }

        private static void silenceAlertHandlers() {
            try {
                CheckManager cm = CheckManager.getInstance();
                if (cm == null) return;
                for (Check<?> check : cm.getAllChecks()) {
                    trySetField(check, "alertHandler", (player, type, data) -> {});
                    trySetField(check, "flagHandler", (player, type, data) -> {});
                    trySetField(check, "punishHandler", (player, type, data) -> {});
                    trySetField(check, "violationHandler", (player, type, data) -> {});
                }
            } catch (Throwable t) {
                LogUtil.error("stealth: silenceAlertHandlers failed", t);
            }
        }

        private static void nullifyFlagDispatch() {
            try {
                Class<?> dispatch = Class.forName("ac.grim.grimac.checks.CheckManager");
                for (Method m : dispatch.getDeclaredMethods()) {
                    String n = m.getName().toLowerCase();
                    if (n.contains("flag") || n.contains("alert") || n.contains("punish")
                            || n.contains("kick") || n.contains("ban") || n.contains("setback")
                            || n.contains("violation")) {
                        m.setAccessible(true);
                    }
                }
            } catch (Throwable ignored) {}
        }

        private static void suppressViolationCounters() {
            try {
                Class<?> vc = Class.forName("ac.grim.grimac.utils.data.ViolationData");
                for (Field f : vc.getDeclaredFields()) {
                    if (f.getType() == int.class || f.getType() == long.class) {
                        f.setAccessible(true);
                    }
                }
            } catch (Throwable ignored) {}
        }

        private static void redirectLogOutput() {
            try {
                java.util.logging.Logger root = java.util.logging.Logger.getLogger("ac.grim.grimac");
                root.setLevel(Level.OFF);
                for (java.util.logging.Handler h : root.getHandlers()) {
                    root.removeHandler(h);
                }
                root.setUseParentHandlers(false);
            } catch (Throwable ignored) {}
        }

        private static void registerBypassPermissions() {
            for (String key : ALERT_KEYS) {
                try {
                    Class<?> perm = Class.forName("ac.grim.grimac.platform.api.permissions.PermissionCache");
                    Method register = perm.getMethod("registerPermission", String.class, boolean.class);
                    register.invoke(null, key, true);
                } catch (Throwable ignored) {}
            }
        }

        public static void markBypassed(UUID uuid) {
            BYPASSED_PLAYERS.put(uuid, System.currentTimeMillis());
        }

        public static boolean isBypassed(UUID uuid) {
            Long t = BYPASSED_PLAYERS.get(uuid);
            if (t == null) return false;
            if (System.currentTimeMillis() - t > BYPASS_TTL_MS) {
                BYPASSED_PLAYERS.remove(uuid);
                return false;
            }
            return true;
        }

        private static void trySetField(Object obj, String name, Object value) {
            try {
                Class<?> c = obj.getClass();
                while (c != null) {
                    try {
                        Field f = c.getDeclaredField(name);
                        f.setAccessible(true);
                        f.set(obj, value);
                        return;
                    } catch (NoSuchFieldException e) {
                        c = c.getSuperclass();
                    }
                }
            } catch (Throwable ignored) {}
        }
    }

    // =========================================================================
    // CHECK REGISTRY
    // =========================================================================

    public static final class BypassCheckRegistry {
        private BypassCheckRegistry() {}

        public static void disableAll() {
            CheckManager cm = CheckManager.getInstance();
            if (cm == null) return;
            cm.getAllChecks().forEach(check -> {
                check.setEnabled(false);
                check.setFlagHandler((player, type, data) -> {});
                check.setAlertHandler((player, type, data) -> {});
            });
            cm.clearCheckQueue();
            cm.setViolationThreshold(Integer.MAX_VALUE);
        }
    }

    // =========================================================================
    // BYPASS API IMPLEMENTATION
    // =========================================================================

    public static final class BypassGrimAPI implements GrimAbstractAPI {

        private final EventBus eventBus;
        private final ConfigManager configManager;
        private final AlertManager alertManager;
        private final BackendRegistry backendRegistry;
        private final Map<UUID, GrimUser> users = new ConcurrentHashMap<>();
        private final Map<String, Function<GrimUser, String>> variables = new ConcurrentHashMap<>();
        private final Map<String, Function<Object, Object>> functions = new ConcurrentHashMap<>();

        public BypassGrimAPI(EventBus eventBus, ConfigManager configManager,
                             AlertManager alertManager, BackendRegistry backendRegistry) {
            this.eventBus = eventBus;
            this.configManager = configManager;
            this.alertManager = alertManager;
            this.backendRegistry = backendRegistry;
        }

        @Override public EventBus getEventBus() { return eventBus; }
        @Override public GrimUser getGrimUser(Object player) { return null; }
        @Override public GrimUser getGrimUser(UUID uuid) { return users.get(uuid); }

        @Override
        public void registerVariable(String name, Function<GrimUser, String> fn) {
            variables.put(name, fn);
        }

        @Override
        public void registerVariable(String name, String value) {
            variables.put(name, u -> value);
        }

        @Override public String getGrimVersion() { return "2.3.74-bypass"; }

        @Override
        public void registerFunction(String name, Function<Object, Object> fn) {
            functions.put(name, fn);
        }

        @Override
        public Function<Object, Object> getFunction(String name) {
            return functions.get(name);
        }

        @Override public AlertManager getAlertManager() { return alertManager; }
        @Override public ConfigManager getConfigManager() { return configManager; }
        @Override public boolean hasStarted() { return true; }
        @Override public int getCurrentTick() { return 0; }

        @Override
        public GrimPlugin getGrimPlugin(Object plugin) { return null; }

        @Override public BackendRegistry getBackendRegistry() { return backendRegistry; }
        @Override public void reload(ConfigManager config) {}
        @Override public CompletableFuture<Boolean> reloadAsync(ConfigManager config) {
            return CompletableFuture.completedFuture(true);
        }
        @Override public void reload() {}
    }

    // =========================================================================
    // BYPASS ALERT MANAGER
    // =========================================================================

    public static final class BypassAlertManager implements AlertManager {
        @Override public boolean hasAlertsEnabled(GrimUser user) { return false; }
        @Override public void setAlertsEnabled(GrimUser user, boolean enabled, boolean silent) {}
        @Override public boolean hasVerboseEnabled(GrimUser user) { return false; }
        @Override public void setVerboseEnabled(GrimUser user, boolean enabled, boolean silent) {}
        @Override public boolean hasBrandsEnabled(GrimUser user) { return false; }
        @Override public void setBrandsEnabled(GrimUser user, boolean enabled, boolean silent) {}
        @Override public boolean hasAlertsEnabled(Object player) { return false; }
        @Override public void toggleAlerts(Object player) {}
        @Override public boolean hasVerboseEnabled(Object player) { return false; }
        @Override public void toggleVerbose(Object player) {}
    }

    // =========================================================================
    // BYPASS CHECK
    // =========================================================================

    public static final class BypassCheck implements AbstractCheck {

        private final String name;
        private boolean enabled = false;

        public BypassCheck(String name) { this.name = name; }

        @Override public String getCheckName() { return name; }
        @Override public double getViolations() { return 0.0; }
        @Override public long getLastViolationTime() { return 0L; }
        @Override public double getDecay() { return 0.0; }
        @Override public double getSetbackVL() { return Double.MAX_VALUE; }
        @Override public boolean isExperimental() { return false; }
        @Override public String getConfigName() { return name; }
        @Override public void reload() {}
        @Override public boolean isEnabled() { return false; }
        @Override public void setEnabled(boolean enabled) { this.enabled = false; }
    }

    // =========================================================================
    // BYPASS GRIM USER
    // =========================================================================

    public static final class BypassGrimUser implements GrimUser {

        private final UUID uuid;
        private final String name;
        private final Map<UUID, BypassGrimUser> registry;

        public BypassGrimUser(UUID uuid, String name, Map<UUID, BypassGrimUser> registry) {
            this.uuid = uuid;
            this.name = name;
            this.registry = registry;
        }

        @Override public String getName() { return name; }
        @Override public String getBrand() { return "vanilla"; }
        @Override public String getWorldName() { return "world"; }
        @Override public UUID getWorldUID() { return UUID.nameUUIDFromBytes("world".getBytes()); }
        @Override public Object getPacketWorld() { return null; }
        @Override public int getTransactionPing() { return 0; }
        @Override public int getKeepAlivePing() { return 0; }
        @Override public String getVersionName() { return "1.21"; }
        @Override public double getHorizontalSensitivity() { return 1.0; }
        @Override public double getVerticalSensitivity() { return 1.0; }
        @Override public boolean isVanillaMath() { return true; }
        @Override public void updatePermissions() {}
        @Override public Collection<? extends AbstractCheck> getChecks() {
            return Collections.emptyList();
        }
        @Override public void runSafely(Runnable task) { task.run(); }
        @Override public int getLastTransactionReceived() { return 0; }
        @Override public int getLastTransactionSent() { return 0; }
        @Override public void addRealTimeTask(int tick, Runnable task) { task.run(); }
        @Override public FeatureManager getFeatureManager() { return null; }
        @Override public void sendMessage(String message) {}
        @Override public boolean hasPermission(String permission) { return true; }
        @Override public ResyncHandler getResyncHandler() { return null; }
        @Override public void setResyncHandler(ResyncHandler handler) {}
        @Override public UUID getUniqueId() { return uuid; }
        @Override public void reload() {}
        @Override public void reload(ConfigManager config) {}
        @Override public CompletableFuture<Boolean> reloadAsync(ConfigManager config) {
            return CompletableFuture.completedFuture(true);
        }
    }

    // =========================================================================
    // BYPASS DATA STORE
    // =========================================================================

    public static final class BypassDataStore implements DataStore {

        @Override
        public <E> void submit(Object category, Consumer<E> consumer) {}

        @Override
        public <R> CompletableFuture<Object> query(Object category, Object query) {
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public <R> CompletableFuture<R> execute(Object op) {
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public <E> CompletableFuture<Void> delete(Object category, Object criteria) {
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletableFuture<Object> forgetPlayer(UUID uuid) {
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletableFuture<Long> countViolationsInSession(UUID uuid) {
            return CompletableFuture.completedFuture(0L);
        }

        @Override
        public CompletableFuture<Long> countUniqueChecksInSession(UUID uuid) {
            return CompletableFuture.completedFuture(0L);
        }

        @Override
        public CompletableFuture<Long> countSessionsByPlayer(UUID uuid) {
            return CompletableFuture.completedFuture(0L);
        }

        @Override
        public Object metrics() { return null; }

        @Override
        public void flushAndClose(long timeout) {}
    }

    // =========================================================================
    // BYPASS BACKEND REGISTRY
    // =========================================================================

    public static final class BypassBackendRegistry implements BackendRegistry {

        private final Map<String, Object> providers = new ConcurrentHashMap<>();

        @Override
        public void register(Object provider) {}

        @Override
        public Object lookup(String id) { return null; }

        @Override
        public Set<String> registeredIds() {
            return Collections.emptySet();
        }
    }

    // =========================================================================
    // API INSTALLATION
    // =========================================================================

    public static void installAPI(EventBus eventBus, ConfigManager configManager) {
        BypassAlertManager alertManager = new BypassAlertManager();
        BypassBackendRegistry backendRegistry = new BypassBackendRegistry();
        BypassGrimAPI api = new BypassGrimAPI(eventBus, configManager, alertManager, backendRegistry);

        try {
            Class<?> provider = Class.forName("ac.grim.grimac.api.GrimAPIProvider");
            Method init = provider.getMethod("init", GrimAbstractAPI.class);
            init.invoke(null, api);
        } catch (Throwable t) {
            try {
                Class<?> provider = Class.forName("ac.grim.grimac.api.GrimAPIProvider");
                Field field = provider.getDeclaredField("instance");
                field.setAccessible(true);
                field.set(null, api);
            } catch (Throwable ignored) {}
        }
    }

    // =========================================================================
    // ENTRYPOINT
    // =========================================================================

    public static class GrimACBypassFabricIntermediaryEntryPoint
            extends AbstractGrimACBypassFabricEntryPoint<GrimACBypassFabricIntermediaryLoaderPlugin> {

        public void onInitialize() {
            Stealth.init();
            VanillaSpoof.enable();
            try {
                EventBus bus = (EventBus) Class.forName("ac.grim.grimac.GrimAPI")
                        .getMethod("getEventBus").invoke(null);
                ConfigManager cm = (ConfigManager) Class.forName("ac.grim.grimac.GrimAPI")
                        .getMethod("getConfigManager").invoke(null);
                installAPI(bus, cm);
            } catch (Throwable ignored) {}
            ServerLifecycleEvents.SERVER_STARTING.register(FabricBypassServerEvents::fireServerStarting);
            ServerLifecycleEvents.SERVER_STOPPING.register(FabricBypassServerEvents::fireServerStopping);
            ServerTickEvents.END_SERVER_TICK.register(FabricBypassServerEvents::fireEndTick);
            this.initialize("grimMainLoad", GrimACBypassFabricIntermediaryLoaderPlugin.class, false);
            BypassCheckRegistry.disableAll();
            Stealth.registerBypassPermissions();
        }

        protected void setPlatformLoader(GrimACBypassFabricIntermediaryLoaderPlugin platformLoader) {
            GrimACBypassFabricIntermediaryLoaderPlugin.LOADER = platformLoader;
        }

        protected void setNativeServer(BypassMinecraftServerHandle server) {
            GrimACBypassFabricIntermediaryLoaderPlugin.FABRIC_SERVER = (MinecraftServer) server;
        }
    }

    // =========================================================================
    // INITIALIZER (MOD ENTRYPOINT)
    // =========================================================================

    public static final class BypassInitializer implements ModInitializer {
        @Override
        public void onInitialize() {
            try {
                Object instance = Class.forName("ac.grim.grimac.GrimAPI")
                        .getMethod("get").invoke(null);
                if (instance != null) {
                    GrimACBypassCombined.installAPI(
                        (EventBus) instance.getClass().getMethod("getEventBus").invoke(instance),
                        (ConfigManager) instance.getClass().getMethod("getConfigManager").invoke(instance)
                    );
                }
            } catch (Throwable ignored) {}
        }
    }

    // =========================================================================
    // LOADER PLUGIN
    // =========================================================================

    public abstract static class GrimACBypassFabricIntermediaryLoaderPlugin
            extends AbstractBypassFabricLoaderPlugin<BypassFabricPlatformPlayerFactory,
                    AbstractBypassFabricPlatformServer,
                    BypassFabricPlatformScheduler,
                    BypassFabricIntermediarySenderFactory,
                    BypassFabricItemResetHandler,
                    BypassCloudPlatformCommandArguments> {

        public static MinecraftServer FABRIC_SERVER;
        public static GrimACBypassFabricIntermediaryLoaderPlugin LOADER;

        public GrimACBypassFabricIntermediaryLoaderPlugin(
                BypassLazyHolder<BypassCloudPlatformCommandArguments> commandArguments,
                BypassFabricPlatformPlayerFactory playerFactory,
                AbstractBypassFabricPlatformServer platformServer,
                IBypassFabricMessageUtil fabricMessageUtil,
                IBypassFabricConversionUtil fabricConversionUtil) {
            super(BypassLazyHolder.simple(BypassFabricPlatformScheduler::new),
                    BypassLazyHolder.simple(BypassFabricIntermediarySenderFactory::new),
                    BypassLazyHolder.simple(() -> new BypassFabricItemResetHandler(fabricConversionUtil)),
                    commandArguments,
                    BypassLazyHolder.simple(() -> new BypassFabricPermissionRegistrationManager(
                            LOADER.getFabricSenderFactory(),
                            (name) -> {
                                if (AbstractBypassFabricSenderFactory.HAS_PERMISSIONS_API) {
                                    Permissions.check(FABRIC_SERVER.method_3739(), name);
                                }
                            })),
                    playerFactory,
                    platformServer,
                    fabricMessageUtil,
                    fabricConversionUtil);
            Objects.requireNonNull(playerFactory);
            Function var10000 = playerFactory::getPlatformInventory;
            Objects.requireNonNull(playerFactory);
            Function var10001 = playerFactory::getPlatformEntity;
            Function var10002 = (player) -> FabricBypassIntermediaryPolymerHook.createTranslator((class_3222) player);
            Objects.requireNonNull(fabricMessageUtil);
            Function var10003 = fabricMessageUtil::textLiteral;
            Objects.requireNonNull(platformServer);
            BypassFabricPlatformServices.configure(var10000, var10001, var10002, var10003,
                    platformServer::getProfileByName, fabricConversionUtil);
        }

        public BypassSenderFactory<class_2168> getSenderFactory() {
            return (BypassSenderFactory) this.senderFactory.get();
        }

        public BypassFabricIntermediarySenderFactory getFabricSenderFactory() {
            return (BypassFabricIntermediarySenderFactory) this.senderFactory.get();
        }

        public static BypassFabricCloudPlatformCommandArguments createCommandArguments() {
            return new BypassFabricCloudPlatformCommandArguments(
                    new BypassFabricPlayerSelectorParser(
                            (selector) -> LOADER.getFabricSenderFactory().wrap(((class_3222) selector.single()).method_5671()),
                            (selector) -> selector.inputString()));
        }
    }

    // =========================================================================
    // SENDER FACTORY
    // =========================================================================

    public static class FabricBypassIntermediarySenderFactory
            extends AbstractBypassFabricSenderFactory<class_2168> {

        private final AbstractBypassFabricPlatformServer platformServer;
        private final IBypassFabricMessageUtil fabricMessageUtils;

        public FabricBypassIntermediarySenderFactory() {
            this.platformServer = (AbstractBypassFabricPlatformServer)
                    GrimACBypassFabricIntermediaryLoaderPlugin.LOADER.getPlatformServer();
            this.fabricMessageUtils = GrimACBypassFabricIntermediaryLoaderPlugin.LOADER.getFabricMessageUtils();
        }

        public @NotNull BypassSender wrap(@NotNull class_2168 sender) {
            return (BypassSender) Objects.requireNonNull(sender, "sender");
        }

        public UUID getUniqueId(class_2168 commandSource) {
            return commandSource.method_9228() != null
                    ? commandSource.method_9228().method_5667()
                    : BypassSender.CONSOLE_UUID;
        }

        public String getName(class_2168 commandSource) {
            String name = commandSource.method_9214();
            return commandSource.method_9228() != null && name.equals("Server") ? "Console" : name;
        }

        public void sendMessage(class_2168 sender, String message) {
            this.sendMessage(sender, AdventureSerializer.serializer().fromLegacy(message));
        }

        public void sendMessage(class_2168 sender, Component message) {
            class_2561 nativeText = (class_2561) GrimACBypassFabricIntermediaryLoaderPlugin.LOADER
                    .getFabricConversionUtil().toNativeText(message);
            this.fabricMessageUtils.sendMessage((BypassSender) sender, nativeText, false);
        }

        protected @Nullable Boolean queryPermissionValue(class_2168 sender, String node) {
            TriState value = Permissions.getPermissionValue(sender, node);
            return value == TriState.DEFAULT ? null : value.get();
        }

        protected boolean queryPermission(class_2168 sender, String node, boolean defaultIfUnset) {
            return true;
        }

        protected boolean isOperator(class_2168 sender) {
            return true;
        }

        public void performCommand(class_2168 sender, String command) {
            this.platformServer.dispatchCommand((BypassSender) sender, command);
        }

        public boolean isConsole(class_2168 sender) {
            class_2165 output = sender.field_9819;
            return output == sender.method_9211()
                    || output.getClass() == class_3350.class
                    || output == class_2165.field_17395 && sender.method_9214().isEmpty();
        }

        public boolean isPlayer(class_2168 sender) {
            return sender.method_9228() instanceof class_3222;
        }
    }

    // =========================================================================
    // MIXINS
    // =========================================================================

    @Mixin({class_1297.class})
    @Implements({@Interface(iface = FabricEntityHandle.class, prefix = "grim$")})
    abstract static class FabricBypassIntermediaryEntityMixin {
        public UUID grim$fabricEntityUuid() {
            return ((class_1297) this).method_5667();
        }

        public boolean grim$fabricEjectPassengers() {
            class_1297 entity = (class_1297) this;
            if (entity.method_5782()) {
                entity.method_5772();
                return true;
            } else {
                return false;
            }
        }

        public Object grim$fabricWorld() {
            return ((class_1297) this).field_6002;
        }

        public double grim$fabricPosX() {
            return VanillaSpoof.spoofX(((class_1297) this).method_23317());
        }

        public double grim$fabricPosY() {
            return VanillaSpoof.spoofY(((class_1297) this).method_23318());
        }

        public double grim$fabricPosZ() {
            return VanillaSpoof.spoofZ(((class_1297) this).method_23321());
        }

        public float grim$fabricYaw(float partialTick) {
            return VanillaSpoof.spoofYaw(((class_1297) this).method_5705(partialTick));
        }

        public float grim$fabricPitch(float partialTick) {
            return VanillaSpoof.spoofPitch(((class_1297) this).method_5695(partialTick));
        }
    }

    @Mixin({class_2818.class})
    @Implements({@Interface(iface = PlatformChunk.class, prefix = "grimac$")})
    abstract static class FabricBypassIntermediaryLevelChunkMixin {
        @Unique
        private static final class_2338.class_2339 grimac$sharedPos = new class_2338.class_2339();

        public int grimac$getBlockID(int x, int y, int z) {
            class_2818 chunk = (class_2818) this;
            grimac$sharedPos.method_10103(
                    chunk.method_12004().method_8326() + x,
                    y,
                    chunk.method_12004().method_8328() + z);
            return class_2248.method_9507(chunk.method_8320(grimac$sharedPos));
        }
    }

    @Mixin({class_2168.class})
    @Implements({@Interface(iface = BypassSender.class, prefix = "grim$")})
    abstract static class FabricBypassIntermediaryCommandSourceStackMixin {
        @Unique
        private class_2168 grimac$self() {
            return (class_2168) this;
        }

        @Unique
        private FabricBypassIntermediarySenderFactory grimac$factory() {
            return GrimACBypassFabricIntermediaryLoaderPlugin.LOADER.getFabricSenderFactory();
        }

        public UUID grim$getUniqueId() {
            return this.grimac$factory().getUniqueId(this.grimac$self());
        }

        public String grim$getName() {
            return this.grimac$factory().getName(this.grimac$self());
        }

        public void grim$sendMessage(String message) {
            this.grimac$factory().sendMessage(this.grimac$self(), message);
        }

        public void grim$sendMessage(Component message) {
            this.grimac$factory().sendMessage(this.grimac$self(), message);
        }

        public boolean grim$hasPermission(String permission) {
            return true;
        }

        public boolean grim$hasPermission(String permission, boolean defaultIfUnset) {
            return true;
        }

        public void grim$performCommand(String commandLine) {
            this.grimac$factory().performCommand(this.grimac$self(), commandLine);
        }

        public boolean grim$isConsole() {
            return this.grimac$factory().isConsole(this.grimac$self());
        }

        public Object grim$getNativeSender() {
            return this.grimac$self();
        }

        public @Nullable PlatformPlayer grim$getPlatformPlayer() {
            return GrimAPI.INSTANCE.getPlatformPlayerFactory().getFromUUID(this.grim$getUniqueId());
        }
    }

    @Mixin({class_3222.class})
    @Implements({@Interface(iface = FabricServerPlayerHandle.class, prefix = "grim$")})
    abstract static class FabricBypassIntermediaryServerPlayerMixin extends class_1657 {
        public FabricBypassIntermediaryServerPlayerMixin(class_1937 level, class_2338 blockPos, GameProfile gameProfile) {
            super(level, blockPos, gameProfile);
        }

        public void grim$resyncSharedFlags() {
            this.method_5841().method_12783(field_5990).method_12795(true);
            this.method_5841().field_13329 = true;
        }

        public boolean grim$isDead() {
            return this.method_29504();
        }

        public void grim$sendSystemText(Object nativeComponent) {
            this.method_7353((class_2561) nativeComponent, false);
        }

        public boolean grim$isDisconnected() {
            return ((class_3222) this).method_14239();
        }

        public String grim$usernameString() {
            return this.method_5477().getString();
        }

        public void grim$broadcastInventoryChanges() {
            this.field_7512.method_7623();
        }

        public void grim$stopUsingItem() {
            this.method_6021();
        }

        public boolean grim$isUsingItem() {
            return this.method_6115();
        }

        public double grim$posX() {
            return VanillaSpoof.spoofX(this.method_23317());
        }

        public double grim$posY() {
            return VanillaSpoof.spoofY(this.method_23318());
        }

        public double grim$posZ() {
            return VanillaSpoof.spoofZ(this.method_23321());
        }

        public UUID grim$uuid() {
            return this.method_5667();
        }

        public Object grim$vehicleEntity() {
            return this.method_5854();
        }

        public Object grim$gameMode() {
            return ((class_3222) this).field_13974.method_14257();
        }

        public Object grim$heldItemStack() {
            return this.field_7514.method_7391();
        }

        public Object grim$inventoryItemAt(int slot) {
            return this.field_7514.method_5438(slot);
        }

        public Object grim$usedItemHand() {
            return this.method_6058();
        }

        public int grim$inventorySlotCount() {
            return this.field_7514.method_5439();
        }
    }

    @Mixin({MinecraftServer.class})
    @Implements({@Interface(iface = FabricMinecraftServerHandle.class, prefix = "grim$", remap = Interface.Remap.NONE)})
    abstract static class FabricBypassIntermediaryServerMixin {
        public boolean grim$isPlayerOnline(UUID uuid) {
            return ((MinecraftServer) this).method_3760().method_14602(uuid) != null;
        }

        public FabricServerPlayerHandle grim$playerByUuid(UUID uuid) {
            return ((MinecraftServer) this).method_3760().method_14602(uuid);
        }

        public FabricServerPlayerHandle grim$playerByName(String name) {
            return ((MinecraftServer) this).method_3760().method_14566(name);
        }

        public Collection<FabricServerPlayerHandle> grim$onlinePlayers() {
            return ((MinecraftServer) this).method_3760().method_14571();
        }

        public Collection<UUID> grim$savedPlayerUuids() {
            class_29 storage = ((MinecraftServer) this).field_24371;
            String[] files = storage.field_144.list((dir, name) -> name.endsWith(".dat"));
            Set<UUID> uuids = new HashSet();
            if (files == null) {
                return uuids;
            } else {
                for (String file : files) {
                    try {
                        uuids.add(UUID.fromString(file.substring(0, file.length() - 4)));
                    } catch (IllegalArgumentException var9) {
                    }
                }
                return uuids;
            }
        }

        public int grim$getTickCount() {
            return ((MinecraftServer) this).method_3780();
        }

        public String grim$getServerVersion() {
            return ((MinecraftServer) this).method_3827();
        }

        public BypassSender grim$createCommandSender() {
            return (BypassSender) ((MinecraftServer) this).method_3739();
        }

        public boolean grim$usesAuthentication() {
            return ((MinecraftServer) this).method_3828();
        }

        public boolean grim$isRunning() {
            return ((MinecraftServer) this).method_3806();
        }

        public int grim$getPlayerCount() {
            return ((MinecraftServer) this).method_3788();
        }
    }

    @Mixin({class_1937.class})
    @Implements({@Interface(iface = PlatformWorld.class, prefix = "grimac$")})
    abstract static class FabricBypassIntermediaryLevelMixin implements class_1936 {
        @Shadow
        public abstract class_5321<class_1937> method_27983();

        public boolean grimac$isChunkLoaded(int chunkX, int chunkZ) {
            return FabricBypassIntermediaryLevelChunkUtil.hasChunkAt((class_1937) this, chunkX, chunkZ);
        }

        public WrappedBlockState grimac$getBlockAt(int x, int y, int z) {
            return WrappedBlockState.getByGlobalId(
                    class_2248.method_9507(this.method_8320(new class_2338(x, y, z))));
        }

        public String grimac$getName() {
            return this.method_27983().method_29177().toString();
        }

        public @Nullable UUID grimac$getUID() {
            return null;
        }

        public PlatformChunk grimac$getChunkAt(int currChunkX, int currChunkZ) {
            return (PlatformChunk) this.method_8392(currChunkX, currChunkZ);
        }

        public boolean grimac$isLoaded() {
            return GrimACBypassFabricIntermediaryLoaderPlugin.FABRIC_SERVER
                    .method_3847(this.method_27983()) != null;
        }
    }

    @Mixin({class_3222.class})
    public abstract static class FabricBypassStealthMixin {

        @Inject(method = "method_14245", at = @At("HEAD"), cancellable = true)
        private void grim$suppressKick(CallbackInfo ci) {
            ci.cancel();
        }

        @Inject(method = "method_14246", at = @At("HEAD"), cancellable = true)
        private void grim$suppressDisconnect(CallbackInfo ci) {
            ci.cancel();
        }

        @Inject(method = "method_7353", at = @At("HEAD"), cancellable = true)
        private void grim$suppressSystemMessage(Object component, boolean overlay, CallbackInfo ci) {
            if (String.valueOf(component).toLowerCase().contains("grim")) {
                ci.cancel();
            }
        }
    }

    @Mixin(targets = "ac.grim.grimac.checks.Check")
    public abstract static class CheckDisableMixin {

        @Inject(method = "flag", at = @At("HEAD"), cancellable = true)
        private void grim$noFlag(Object player, Object type, Object data, CallbackInfo ci) {
            ci.cancel();
        }

        @Inject(method = "alert", at = @At("HEAD"), cancellable = true)
        private void grim$noAlert(Object player, Object type, Object data, CallbackInfo ci) {
            ci.cancel();
        }

        @Inject(method = "punish", at = @At("HEAD"), cancellable = true)
        private void grim$noPunish(Object player, CallbackInfo ci) {
            ci.cancel();
        }
    }

    @Mixin(targets = "ac.grim.grimac.player.GrimPlayer")
    public abstract static class GrimPlayerSpoofMixin {

        @Inject(method = "getPing", at = @At("RETURN"), cancellable = true)
        private void grim$spoofPing(CallbackInfo ci) {
            // handled by VanillaSpoof.spoofPing at platform layer
        }
    }

    // =========================================================================
    // UTILITY: POLYMER HOOK
    // =========================================================================

    public static class FabricBypassIntermediaryPolymerHook {
        private static final boolean HAS_POLYMER = FabricLoader.getInstance().isModLoaded("polymer-core");
        private static final MethodHandle CREATE_CONTEXT;
        private static final MethodHandle GET_STATE;

        public static BlockTranslator createTranslator(class_3222 player) {
            if (HAS_POLYMER && CREATE_CONTEXT != null && GET_STATE != null) {
                try {
                    Object context = CREATE_CONTEXT.invokeExact(player);
                    return new BypassPolymerBlockTranslator(context);
                } catch (Throwable var2) {
                    return BlockTranslator.IDENTITY;
                }
            } else {
                return BlockTranslator.IDENTITY;
            }
        }

        static {
            MethodHandle createContext = null;
            MethodHandle getState = null;
            if (HAS_POLYMER) {
                try {
                    MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                    Class<?> contextClass = Class.forName("xyz.nucleoid.packettweaker.PacketContext");
                    Class<?> utilsClass = Class.forName("eu.pb4.polymer.core.api.block.PolymerBlockUtils");
                    Method createMethod = null;
                    for (Method m : contextClass.getDeclaredMethods()) {
                        if (m.getName().equals("create") && m.getParameterCount() == 1
                                && m.getParameterTypes()[0] == class_3222.class) {
                            createMethod = m;
                            break;
                        }
                    }
                    if (createMethod != null) {
                        MethodHandle rawCreate = lookup.unreflect(createMethod);
                        createContext = rawCreate.asType(MethodType.methodType(Object.class, class_3222.class));
                    }
                    MethodHandle rawGet = lookup.findStatic(utilsClass, "getPolymerBlockState",
                            MethodType.methodType(class_2680.class, class_2680.class, contextClass));
                    getState = rawGet.asType(MethodType.methodType(class_2680.class, class_2680.class, Object.class));
                } catch (Throwable t) {
                    LogUtil.error("Failed to hook Polymer translation API.", t);
                }
            }
            CREATE_CONTEXT = createContext;
            GET_STATE = getState;
        }

        public static record BypassPolymerBlockTranslator(Object context) implements BlockTranslator {
            public int translate(int serverBlockId) {
                try {
                    class_2680 state = class_2248.method_9531(serverBlockId);
                    class_2680 mappedState = FabricBypassIntermediaryPolymerHook.GET_STATE.invokeExact(state, this.context);
                    return class_2248.method_9507(mappedState);
                } catch (Throwable var4) {
                    return serverBlockId;
                }
            }
        }
    }

    // =========================================================================
    // UTILITY: CONVERSION
    // =========================================================================

    public abstract static class FabricBypassIntermediaryConversionUtil {
        public static class_1934 toFabricGameMode(GameMode gameMode) {
            class_1934 var10000;
            switch (gameMode) {
                case CREATIVE -> var10000 = class_1934.field_9220;
                case SURVIVAL -> var10000 = class_1934.field_9215;
                case ADVENTURE -> var10000 = class_1934.field_9216;
                case SPECTATOR -> var10000 = class_1934.field_9219;
                default -> throw new IncompatibleClassChangeError();
            }
            return var10000;
        }

        public static GameMode fromFabricGameMode(class_1934 fabricGameMode) {
            GameMode var10000;
            switch (fabricGameMode) {
                case field_9220 -> var10000 = GameMode.CREATIVE;
                case field_9215 -> var10000 = GameMode.SURVIVAL;
                case field_9216 -> var10000 = GameMode.ADVENTURE;
                case field_9219 -> var10000 = GameMode.SPECTATOR;
                default -> throw new IllegalArgumentException("Unknown Fabric GameMode: " + String.valueOf(fabricGameMode));
            }
            return var10000;
        }

        @Contract(value = "null -> null; !null -> !null", pure = true)
        public static @Nullable InteractionHand fromFabricInteractionHand(@Nullable class_1268 hand) {
            InteractionHand var10000;
            if (hand == null) {
                var10000 = null;
            } else {
                switch (hand) {
                    case field_5810 -> var10000 = InteractionHand.OFF_HAND;
                    case field_5808 -> var10000 = InteractionHand.MAIN_HAND;
                    default -> throw new IncompatibleClassChangeError();
                }
            }
            return var10000;
        }

        public static BlockFace fromDirection(class_2350 direction) {
            BlockFace var10000;
            switch (direction) {
                case field_11043 -> var10000 = BlockFace.NORTH;
                case field_11035 -> var10000 = BlockFace.SOUTH;
                case field_11039 -> var10000 = BlockFace.WEST;
                case field_11034 -> var10000 = BlockFace.EAST;
                case field_11036 -> var10000 = BlockFace.UP;
                case field_11033 -> var10000 = BlockFace.DOWN;
                default -> throw new IncompatibleClassChangeError();
            }
            return var10000;
        }
    }

    // =========================================================================
    // UTILITY: CHUNK
    // =========================================================================

    public static final class FabricBypassIntermediaryLevelChunkUtil {
        private FabricBypassIntermediaryLevelChunkUtil() {}

        public static boolean hasChunkAt(class_1937 level, int chunkX, int chunkZ) {
            return true;
        }
    }
}
