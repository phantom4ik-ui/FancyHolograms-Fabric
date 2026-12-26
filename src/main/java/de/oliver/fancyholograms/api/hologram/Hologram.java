package de.oliver.fancyholograms.api.hologram;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import de.oliver.fancyholograms.FancyHolograms;
import de.oliver.fancyholograms.FHFeatureFlags;
import de.oliver.fancyholograms.api.data.HologramColor;
import de.oliver.fancyholograms.api.data.HologramData;
import de.oliver.fancyholograms.api.data.TextHologramData;
import de.oliver.fancyholograms.api.data.property.Visibility;
import de.oliver.fancyholograms.text.PlaceholderSupport;
import de.oliver.fancyholograms.text.TextFormatter;
import de.oliver.fancyholograms.util.BedrockHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Base class representing a packet-based hologram backed by Display entities.
 */
public abstract class Hologram {

    public static final int LINE_WIDTH = 1000;
    public static final HologramColor TRANSPARENT = HologramColor.TRANSPARENT;

    private static final UUID NULL_PLAYER_KEY = new UUID(0L, 0L);

    protected final @NotNull HologramData data;
    protected final @NotNull Set<UUID> viewers = ConcurrentHashMap.newKeySet();

    private final Cache<UUID, Component> cachedTextPerPlayer = CacheBuilder.newBuilder()
            .expireAfterAccess(Duration.ofMinutes(5))
            .maximumSize(512)
            .build();
    private volatile @Nullable String lastRawText;

    protected Hologram(@NotNull HologramData data) {
        this.data = data;
    }

    public @NotNull String getName() {
        return data.getName();
    }

    public final @NotNull HologramData getData() {
        return this.data;
    }

    /**
     * Returns the packet-only entity ID of this hologram.
     */
    public abstract int getEntityId();

    protected abstract void create();

    protected abstract void delete();

    protected abstract void update();

    protected abstract boolean show(@NotNull ServerPlayer player);

    protected abstract boolean hide(@NotNull ServerPlayer player);

    protected abstract void refresh(@NotNull ServerPlayer player);

    public final void createHologram() {
        create();
    }

    public final void deleteHologram() {
        delete();
    }

    public final void showHologram(@NotNull Collection<? extends ServerPlayer> players) {
        players.forEach(this::showHologram);
    }

    public final void showHologram(@NotNull ServerPlayer player) {
        forceShowHologram(player);
    }

    public final void forceShowHologram(@NotNull ServerPlayer player) {
        show(player);
        if (this.getData().getVisibility() == Visibility.MANUAL) {
            Visibility.ManualVisibility.addDistantViewer(this, player.getUUID());
        }
    }

    public final void hideHologram(@NotNull Collection<? extends ServerPlayer> players) {
        players.forEach(this::hideHologram);
    }

    public final void hideHologram(@NotNull ServerPlayer player) {
        forceHideHologram(player);
    }

    public final void forceHideHologram(@NotNull ServerPlayer player) {
        hide(player);
        if (this.getData().getVisibility() == Visibility.MANUAL) {
            Visibility.ManualVisibility.removeDistantViewer(this, player.getUUID());
        }
    }

    public final void queueUpdate() {
        data.setHasChanges(true);
    }

    public final void forceUpdate() {
        clearTextCache();
        update();
    }

    public void refreshForViewers() {
        MinecraftServer server = FancyHolograms.canGet() ? FancyHolograms.get().getServer() : null;
        if (server == null) {
            return;
        }
        List<ServerPlayer> players = new ArrayList<>();
        for (UUID uuid : getViewers()) {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player != null) {
                players.add(player);
            }
        }
        refreshHologram(players);
    }

    public void refreshForViewersInWorld() {
        ServerLevel world = data.getLocation().getLevel();
        if (world == null) {
            return;
        }
        MinecraftServer server = world.getServer();
        List<ServerPlayer> players = new ArrayList<>();
        for (UUID uuid : getViewers()) {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player != null && player.level() == world) {
                players.add(player);
            }
        }
        refreshHologram(players);
    }

    public final void refreshHologram(@NotNull ServerPlayer player) {
        refresh(player);
    }

    public final void refreshHologram(@NotNull Collection<? extends ServerPlayer> players) {
        players.forEach(this::refreshHologram);
    }

    public final @NotNull Set<UUID> getViewers() {
        return new HashSet<>(this.viewers);
    }

    public final boolean isViewer(@NotNull ServerPlayer player) {
        return isViewer(player.getUUID());
    }

    public final boolean isViewer(@NotNull UUID uuid) {
        return this.viewers.contains(uuid);
    }

    public void removeViewerWithoutPacket(@NotNull UUID uuid) {
        this.viewers.remove(uuid);
        this.cachedTextPerPlayer.invalidate(uuid);
    }

    protected boolean shouldShowTo(@NotNull ServerPlayer player) {
        if (!meetsVisibilityConditions(player)) {
            return false;
        }
        return isWithinVisibilityDistance(player);
    }

    public boolean meetsVisibilityConditions(@NotNull ServerPlayer player) {
        if (FHFeatureFlags.DISABLE_HOLOGRAMS_FOR_BEDROCK_PLAYERS.isEnabled() && BedrockHelper.isBedrockPlayer(player)) {
            return false;
        }
        return this.getData().getVisibility().canSee(player, this);
    }

    public boolean isWithinVisibilityDistance(@NotNull ServerPlayer player) {
        var location = getData().getLocation();
        if (!location.isSameWorld(player.level())) {
            return false;
        }
        int visibilityDistance = data.getVisibilityDistance();
        double distanceSquared = location.distanceSquared(player);
        return distanceSquared <= (double) visibilityDistance * (double) visibilityDistance;
    }

    public void updateShownStateFor(@NotNull ServerPlayer player) {
        forceUpdateShownStateFor(player);
    }

    public void forceUpdateShownStateFor(@NotNull ServerPlayer player) {
        boolean isShown = isViewer(player);

        if (meetsVisibilityConditions(player)) {
            if (isWithinVisibilityDistance(player)) {
                if (!isShown) {
                    show(player);
                    if (getData().getVisibility() == Visibility.MANUAL) {
                        Visibility.ManualVisibility.removeDistantViewer(this, player.getUUID());
                    }
                }
            } else {
                if (isShown) {
                    hide(player);
                    if (getData().getVisibility() == Visibility.MANUAL) {
                        Visibility.ManualVisibility.addDistantViewer(this, player.getUUID());
                    }
                }
            }
        } else {
            if (isShown) {
                hide(player);
            }
        }
    }

    public final @Nullable Component getShownText(@Nullable ServerPlayer player) {
        if (!(getData() instanceof TextHologramData textData)) {
            return null;
        }

        String raw = String.join("\n", textData.getText());
        boolean cacheEnabled = FancyHolograms.canGet()
                && FancyHolograms.get().getHologramConfiguration().isTextCacheEnabled()
                && textData.getTextUpdateInterval() < 1;

        if (!Objects.equals(raw, lastRawText)) {
            lastRawText = raw;
            cachedTextPerPlayer.invalidateAll();
        }

        UUID key = player != null ? player.getUUID() : NULL_PLAYER_KEY;
        if (cacheEnabled) {
            Component cached = cachedTextPerPlayer.getIfPresent(key);
            if (cached != null) {
                return cached;
            }
        }

        String withPlaceholders = PlaceholderSupport.apply(raw, player);
        Component parsed = TextFormatter.parse(withPlaceholders);

        if (cacheEnabled) {
            cachedTextPerPlayer.put(key, parsed);
        }
        return parsed;
    }

    public void clearTextCache() {
        cachedTextPerPlayer.invalidateAll();
    }

    @Override
    public final boolean equals(@Nullable Object o) {
        if (this == o) return true;
        if (!(o instanceof Hologram that)) return false;
        return Objects.equals(this.getData(), that.getData());
    }

    @Override
    public final int hashCode() {
        return Objects.hash(this.getData());
    }
}
