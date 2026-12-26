package de.oliver.fancyholograms.api;

import de.oliver.fancyholograms.FancyHolograms;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ScheduledExecutorService;

public interface FancyHologramsPlugin {

    static @NotNull FancyHologramsPlugin get() {
        return FancyHolograms.get();
    }

    static boolean isEnabled() {
        return FancyHolograms.canGet();
    }

    @Nullable MinecraftServer getServer();

    @NotNull Logger getLogger();

    @NotNull Path getConfigDirectory();

    @NotNull HologramManager getHologramManager();

    @NotNull HologramConfiguration getHologramConfiguration();

    void setHologramConfiguration(@NotNull HologramConfiguration configuration, boolean reload);

    @NotNull HologramStorage getHologramStorage();

    void setHologramStorage(@NotNull HologramStorage storage, boolean reload);

    @NotNull ScheduledExecutorService getHologramThread();

    @NotNull ExecutorService getFileStorageExecutor();
}
