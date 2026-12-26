package de.oliver.fancyholograms;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import de.oliver.fancyholograms.api.HologramManager;
import de.oliver.fancyholograms.api.data.HologramData;
import de.oliver.fancyholograms.api.data.TextHologramData;
import de.oliver.fancyholograms.api.events.HologramsLoadedEvent;
import de.oliver.fancyholograms.api.events.HologramsUnloadedEvent;
import de.oliver.fancyholograms.api.hologram.Hologram;
import de.oliver.fancyholograms.util.WorldHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnmodifiableView;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Manages hologram registration, loading, saving, visibility tracking, dirty updates,
 * and timed placeholder refreshes.
 */
public final class HologramManagerImpl implements HologramManager {

    private final @NotNull FancyHolograms mod;
    private final @NotNull Function<HologramData, Hologram> adapter;
    private final Map<String, Hologram> holograms = new ConcurrentHashMap<>();

    private final Cache<String, Long> textUpdateTimes = CacheBuilder.newBuilder()
            .expireAfterAccess(Duration.ofMinutes(5))
            .build();

    private volatile boolean isLoaded = false;
    private int visibilityTickCounter = 0;
    private long lastDirtyCheckMs = 0L;
    private long lastAutosaveMs = System.currentTimeMillis();

    public HologramManagerImpl(@NotNull FancyHolograms mod, @NotNull Function<HologramData, Hologram> adapter) {
        this.mod = mod;
        this.adapter = adapter;
    }

    @Override
    public @NotNull @UnmodifiableView Collection<Hologram> getHolograms() {
        return Collections.unmodifiableCollection(this.holograms.values());
    }

    @Override
    public @NotNull @UnmodifiableView Collection<Hologram> getPersistentHolograms() {
        return this.holograms.values().stream()
                .filter(h -> h.getData().isPersistent())
                .toList();
    }

    @Override
    public @NotNull Optional<Hologram> getHologram(@NotNull String name) {
        return Optional.ofNullable(this.holograms.get(name.toLowerCase(Locale.ROOT)));
    }

    @Override
    public void addHologram(@NotNull Hologram hologram) {
        this.holograms.put(hologram.getData().getName().toLowerCase(Locale.ROOT), hologram);
    }

    @Override
    public void removeHologram(@NotNull Hologram hologram) {
        removeHologram(hologram.getData().getName());
    }

    @Override
    public @NotNull Optional<Hologram> removeHologram(@NotNull String name) {
        Optional<Hologram> removed = Optional.ofNullable(this.holograms.remove(name.toLowerCase(Locale.ROOT)));
        removed.ifPresent(hologram -> {
            MinecraftServer server = mod.getServer();
            if (server != null) {
                for (UUID viewerId : hologram.getViewers()) {
                    ServerPlayer player = server.getPlayerList().getPlayer(viewerId);
                    if (player != null) {
                        hologram.forceHideHologram(player);
                    }
                }
            }
            hologram.deleteHologram();
            mod.getFileStorageExecutor().submit(() -> mod.getHologramStorage().delete(hologram));
        });
        return removed;
    }

    @Override
    public @NotNull Hologram create(@NotNull HologramData data) {
        Hologram hologram = this.adapter.apply(data);
        hologram.createHologram();
        return hologram;
    }

    @Override
    public void saveHolograms() {
        if (!isLoaded) {
            return;
        }
        Collection<Hologram> persistent = List.copyOf(getPersistentHolograms());
        mod.getHologramStorage().saveBatch(persistent, false);
    }

    public void saveHologramAsync(@NotNull Hologram hologram) {
        if (hologram.getData().isPersistent()) {
            mod.getFileStorageExecutor().submit(() -> mod.getHologramStorage().save(hologram));
        }
    }

    @Override
    public void loadHolograms() {
        MinecraftServer server = mod.getServer();
        if (server == null) {
            return;
        }

        List<Hologram> allLoaded = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            String worldName = WorldHelper.getWorldName(level);
            Collection<Hologram> loaded = mod.getHologramStorage().loadAll(worldName);
            for (Hologram hologram : loaded) {
                addHologram(hologram);
                allLoaded.add(hologram);
            }
        }

        isLoaded = true;
        new HologramsLoadedEvent(allLoaded).callEvent();

        if (mod.getHologramConfiguration().isHologramLoadLogging()) {
            FancyHolograms.LOGGER.info("Loaded {} hologram(s) across all loaded worlds", allLoaded.size());
        }

        // Immediately show loaded holograms to online players within range
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            for (Hologram hologram : allLoaded) {
                hologram.forceUpdateShownStateFor(player);
            }
        }
    }

    @Override
    public void loadHolograms(@NotNull String world) {
        Collection<Hologram> loaded = mod.getHologramStorage().loadAll(world);
        for (Hologram hologram : loaded) {
            addHologram(hologram);
        }
        isLoaded = true;
        new HologramsLoadedEvent(List.copyOf(loaded)).callEvent();

        if (mod.getHologramConfiguration().isHologramLoadLogging()) {
            FancyHolograms.LOGGER.info("Loaded {} hologram(s) for world {}", loaded.size(), world);
        }
    }

    @Override
    public void reloadHolograms() {
        unloadHolograms();
        loadHolograms();
    }

    @Override
    public void unloadHolograms() {
        MinecraftServer server = mod.getServer();
        List<Hologram> unloaded = new ArrayList<>();

        for (Hologram hologram : getPersistentHolograms()) {
            this.holograms.remove(hologram.getName().toLowerCase(Locale.ROOT));
            unloaded.add(hologram);

            if (server != null) {
                for (UUID viewer : hologram.getViewers()) {
                    ServerPlayer player = server.getPlayerList().getPlayer(viewer);
                    if (player != null) {
                        hologram.forceHideHologram(player);
                    }
                }
            }
            hologram.deleteHologram();
        }

        new HologramsUnloadedEvent(unloaded).callEvent();
    }

    @Override
    public void unloadHolograms(@NotNull String world) {
        MinecraftServer server = mod.getServer();
        String normalized = WorldHelper.normalizeWorldName(world);
        List<Hologram> matching = getPersistentHolograms().stream()
                .filter(h -> WorldHelper.normalizeWorldName(h.getData().getLocation().getWorldName()).equalsIgnoreCase(normalized))
                .toList();

        if (matching.isEmpty()) {
            return;
        }

        mod.getHologramStorage().saveBatch(matching, false);
        List<ServerPlayer> online = server != null ? List.copyOf(server.getPlayerList().getPlayers()) : List.of();

        for (Hologram hologram : matching) {
            this.holograms.remove(hologram.getName().toLowerCase(Locale.ROOT));
            for (ServerPlayer player : online) {
                if (hologram.isViewer(player)) {
                    hologram.forceHideHologram(player);
                }
            }
            hologram.deleteHologram();
        }

        new HologramsUnloadedEvent(matching).callEvent();
    }

    /**
     * Called every server tick on the main server thread for 100% thread-safe packet dispatch.
     */
    public void tick(@NotNull MinecraftServer server) {
        if (!isLoaded) {
            return;
        }

        long now = System.currentTimeMillis();
        var cfg = mod.getHologramConfiguration();

        // 1. Visibility distance & permission checks every update_visibility_interval ticks
        visibilityTickCounter++;
        int visibilityInterval = Math.max(1, cfg.getUpdateVisibilityInterval());
        if (visibilityTickCounter >= visibilityInterval) {
            visibilityTickCounter = 0;
            List<ServerPlayer> players = server.getPlayerList().getPlayers();
            if (!players.isEmpty()) {
                for (Hologram hologram : getHolograms()) {
                    for (ServerPlayer player : players) {
                        hologram.forceUpdateShownStateFor(player);
                    }
                }
            }
        }

        // 2. Flush queued hologram modifications at performance.hologram_update_interval_ms
        if (now - lastDirtyCheckMs >= Math.max(50, cfg.getHologramUpdateInterval())) {
            lastDirtyCheckMs = now;
            for (Hologram hologram : getHolograms()) {
                HologramData data = hologram.getData();
                if (data.hasChanges()) {
                    hologram.forceUpdate();
                    hologram.refreshForViewersInWorld();
                    data.setHasChanges(false);

                    if (data instanceof TextHologramData) {
                        textUpdateTimes.put(data.getName(), now);
                    }
                }
            }
        }

        // 3. Dynamic text placeholder updates per hologram's textUpdateInterval (ms)
        for (Hologram hologram : getHolograms()) {
            if (hologram.getData() instanceof TextHologramData textData) {
                int interval = textData.getTextUpdateInterval();
                if (interval < 1) {
                    continue;
                }
                Long lastUpdate = textUpdateTimes.getIfPresent(textData.getName());
                if (lastUpdate == null || now >= (lastUpdate + interval)) {
                    hologram.refreshForViewersInWorld();
                    textUpdateTimes.put(textData.getName(), now);
                }
            }
        }

        // 4. Periodic autosave
        if (cfg.isAutosaveEnabled()) {
            long autosaveIntervalMs = cfg.getAutosaveInterval() * 60_000L;
            if (now - lastAutosaveMs >= autosaveIntervalMs) {
                lastAutosaveMs = now;
                Collection<Hologram> persistent = List.copyOf(getPersistentHolograms());
                mod.getFileStorageExecutor().submit(() -> mod.getHologramStorage().saveBatch(persistent, false));
            }
        }
    }

    public void clearOnServerStop() {
        try {
            // Ensure any queued async saves finish before the final synchronous save
            mod.getFileStorageExecutor().submit(() -> {}).get(5, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception ignored) {
        }
        saveHolograms();
        this.holograms.clear();
        this.textUpdateTimes.invalidateAll();
        this.isLoaded = false;
    }
}
