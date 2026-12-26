package de.oliver.fancyholograms.listeners;

import de.oliver.fancyholograms.FancyHolograms;
import de.oliver.fancyholograms.api.hologram.Hologram;
import de.oliver.fancyholograms.util.WorldHelper;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Registers all Fabric lifecycle, player, world, and tick listeners for FancyHolograms.
 */
public final class HologramListeners {

    private HologramListeners() {
    }

    public static void register(@NotNull FancyHolograms mod) {
        // Server lifecycle
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            mod.setServer(server);
            mod.getHologramsManager().loadHolograms();
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            mod.getHologramsManager().clearOnServerStop();
            mod.setServer(null);
        });

        // Tick loop for thread-safe visibility updates, dirty flushes, text refreshes & autosave
        ServerTickEvents.END_SERVER_TICK.register(server -> mod.getHologramsManager().tick(server));

        // Dynamic dimension load/unload support
        ServerLevelEvents.LOAD.register((server, level) -> {
            if (mod.getServer() != null) {
                mod.getHologramsManager().loadHolograms(WorldHelper.getWorldName(level));
            }
        });

        ServerLevelEvents.UNLOAD.register((server, level) -> {
            if (mod.getServer() != null) {
                mod.getHologramsManager().unloadHolograms(WorldHelper.getWorldName(level));
            }
        });

        // Player join / disconnect
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.player;
            server.execute(() -> updateAllForPlayer(mod, player));
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer player = handler.player;
            for (Hologram hologram : mod.getHologramsManager().getHolograms()) {
                hologram.removeViewerWithoutPacket(player.getUUID());
            }
        });

        // Dimension change: hide old dimension holograms, show new dimension holograms
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> {
            for (Hologram hologram : mod.getHologramsManager().getHolograms()) {
                if (hologram.isViewer(player)) {
                    hologram.forceHideHologram(player);
                }
                hologram.forceUpdateShownStateFor(player);
            }
        });

        // Respawn: client clears non-tracked entities on respawn, so re-send holograms
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            for (Hologram hologram : mod.getHologramsManager().getHolograms()) {
                hologram.removeViewerWithoutPacket(newPlayer.getUUID());
                hologram.forceUpdateShownStateFor(newPlayer);
            }
        });
    }

    /**
     * Invoked by {@code ServerGamePacketListenerMixin} when the client confirms world load
     * (equivalent to Paper's {@code PlayerClientLoadedWorldEvent} in FancyHolograms 2.13.0).
     */
    public static void onPlayerClientLoaded(@NotNull ServerPlayer player) {
        FancyHolograms mod = FancyHolograms.get();
        var server = mod.getServer();
        if (server == null) {
            return;
        }
        server.execute(() -> updateAllForPlayer(mod, player));
    }

    /**
     * Invoked by {@code ServerGamePacketListenerMixin} when the player changes client locale
     * (implements FancyHolograms 2.13.0's {@code refresh_holograms_on_locale_change}).
     */
    public static void onPlayerLocaleChanged(@NotNull ServerPlayer player) {
        FancyHolograms mod = FancyHolograms.get();
        if (!mod.getHologramConfiguration().isRefreshHologramsOnLocaleChangeEnabled()) {
            return;
        }
        var server = mod.getServer();
        if (server == null) {
            return;
        }
        server.execute(() -> {
            for (Hologram hologram : mod.getHologramsManager().getHolograms()) {
                if (hologram.isViewer(player)) {
                    hologram.clearTextCache();
                    hologram.refreshHologram(player);
                }
            }
        });
    }

    private static void updateAllForPlayer(@NotNull FancyHolograms mod, @NotNull ServerPlayer player) {
        for (Hologram hologram : mod.getHologramsManager().getHolograms()) {
            hologram.forceUpdateShownStateFor(player);
        }
    }
}
