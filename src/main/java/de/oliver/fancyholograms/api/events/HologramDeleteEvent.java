package de.oliver.fancyholograms.api.events;

import de.oliver.fancyholograms.api.hologram.Hologram;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.commands.CommandSourceStack;
import org.jetbrains.annotations.NotNull;

public final class HologramDeleteEvent extends HologramEvent {

    public static final Event<Listener> EVENT = EventFactory.createArrayBacked(Listener.class,
            listeners -> event -> {
                for (Listener listener : listeners) {
                    listener.onHologramDelete(event);
                }
            });

    @FunctionalInterface
    public interface Listener {
        void onHologramDelete(@NotNull HologramDeleteEvent event);
    }

    private final @NotNull CommandSourceStack source;

    public HologramDeleteEvent(@NotNull Hologram hologram, @NotNull CommandSourceStack source) {
        super(hologram);
        this.source = source;
    }

    public @NotNull CommandSourceStack getSource() {
        return source;
    }

    public boolean callEvent() {
        EVENT.invoker().onHologramDelete(this);
        return !isCancelled();
    }
}
