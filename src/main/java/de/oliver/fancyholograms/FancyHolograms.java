package de.oliver.fancyholograms;

import com.google.common.util.concurrent.ThreadFactoryBuilder;
import de.oliver.fancyholograms.api.FancyHologramsPlugin;
import de.oliver.fancyholograms.api.HologramConfiguration;
import de.oliver.fancyholograms.api.HologramManager;
import de.oliver.fancyholograms.api.HologramStorage;
import de.oliver.fancyholograms.commands.HologramCommands;
import de.oliver.fancyholograms.hologram.PacketHologram;
import de.oliver.fancyholograms.listeners.HologramListeners;
import de.oliver.fancyholograms.storage.FlatFileHologramStorage;
import de.oliver.fancyholograms.storage.converter.FHConversionRegistry;
import de.oliver.fancyholograms.util.Constants;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

/**
 * Main Fabric mod entrypoint for FancyHolograms (complete Fabric 26.3 port of FancyHolograms 2.13.0).
 */
public final class FancyHolograms implements ModInitializer, FancyHologramsPlugin {

    public static final Logger LOGGER = LoggerFactory.getLogger("FancyHolograms");

    private static @Nullable FancyHolograms INSTANCE;

    private final Path configDirectory;
    private final ScheduledExecutorService hologramThread;
    private final ExecutorService fileStorageExecutor;

    private @Nullable MinecraftServer server;
    private HologramConfiguration configuration;
    private HologramStorage hologramStorage;
    private HologramManagerImpl hologramsManager;

    public FancyHolograms() {
        INSTANCE = this;
        this.configDirectory = FabricLoader.getInstance().getConfigDir().resolve(Constants.MOD_ID);
        this.hologramThread = Executors.newSingleThreadScheduledExecutor(
                new ThreadFactoryBuilder()
                        .setDaemon(true)
                        .setNameFormat("FancyHolograms-Holograms")
                        .build()
        );
        this.fileStorageExecutor = Executors.newSingleThreadExecutor(
                new ThreadFactoryBuilder()
                        .setDaemon(true)
                        .setPriority(Thread.MIN_PRIORITY + 1)
                        .setNameFormat("FancyHolograms-FileStorageExecutor")
                        .build()
        );
        this.configuration = new FancyHologramsConfiguration();
        this.hologramStorage = new FlatFileHologramStorage(this.configDirectory);
        this.hologramsManager = new HologramManagerImpl(this, PacketHologram::new);
    }

    public static @NotNull FancyHolograms get() {
        return Objects.requireNonNull(INSTANCE, "FancyHolograms is not initialized");
    }

    public static boolean canGet() {
        return INSTANCE != null;
    }

    @Override
    public void onInitialize() {
        configuration.reload(this);
        FHFeatureFlags.load(configDirectory);
        FHConversionRegistry.registerBuiltInConverters();

        HologramListeners.register(this);

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            if (configuration.isRegisterCommands()) {
                HologramCommands.register(this, dispatcher);
            }
        });

        LOGGER.info("Successfully initialized FancyHolograms {} for Fabric (Minecraft 26.3)", Constants.MOD_VERSION);
    }

    @Override
    public @Nullable MinecraftServer getServer() {
        return server;
    }

    public void setServer(@Nullable MinecraftServer server) {
        this.server = server;
    }

    @Override
    public @NotNull Logger getLogger() {
        return LOGGER;
    }

    @Override
    public @NotNull Path getConfigDirectory() {
        return configDirectory;
    }

    public @NotNull HologramManagerImpl getHologramsManager() {
        return hologramsManager;
    }

    @Override
    public @NotNull HologramManager getHologramManager() {
        return hologramsManager;
    }

    @Override
    public @NotNull HologramConfiguration getHologramConfiguration() {
        return configuration;
    }

    @Override
    public void setHologramConfiguration(@NotNull HologramConfiguration configuration, boolean reload) {
        this.configuration = configuration;
        if (reload) {
            configuration.reload(this);
        }
    }

    @Override
    public @NotNull HologramStorage getHologramStorage() {
        return hologramStorage;
    }

    @Override
    public void setHologramStorage(@NotNull HologramStorage storage, boolean reload) {
        this.hologramStorage = storage;
        if (reload) {
            hologramsManager.reloadHolograms();
        }
    }

    @Override
    public @NotNull ScheduledExecutorService getHologramThread() {
        return hologramThread;
    }

    @Override
    public @NotNull ExecutorService getFileStorageExecutor() {
        return fileStorageExecutor;
    }
}
