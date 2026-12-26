package de.oliver.fancyholograms.api.events;

import de.oliver.fancyholograms.api.hologram.Hologram;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

public final class HologramShowEvent extends HologramEvent {

    public static final Event<Listener> EVENT = EventFactory.createArrayBacked(Listener.class,
            listeners -> event -> {
                for (Listener listener : listeners) {
                    listener.onHologramShow(event);
                }
            });

    @FunctionalInterface
    public interface Listener {
        void onHologramShow(@NotNull HologramShowEvent event);
    }

    private final @NotNull ServerPlayer player;

    public HologramShowEvent(@NotNull Hologram hologram, @NotNull ServerPlayer player) {
        super(hologram);
        this.player = player;
    }

    public @NotNull ServerPlayer getPlayer() {
        return player;
    }

    public boolean callEvent() {
        EVENT.invoker().onHologramShow(this);
        return !isCancelled();
    }
}
