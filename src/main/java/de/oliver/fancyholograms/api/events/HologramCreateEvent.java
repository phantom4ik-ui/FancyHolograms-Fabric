package de.oliver.fancyholograms.api.events;

import de.oliver.fancyholograms.api.hologram.Hologram;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.commands.CommandSourceStack;
import org.jetbrains.annotations.NotNull;

public final class HologramCreateEvent extends HologramEvent {

    public static final Event<Listener> EVENT = EventFactory.createArrayBacked(Listener.class,
            listeners -> event -> {
                for (Listener listener : listeners) {
                    listener.onHologramCreate(event);
                }
            });

    @FunctionalInterface
    public interface Listener {
        void onHologramCreate(@NotNull HologramCreateEvent event);
    }

    private final @NotNull CommandSourceStack source;

    public HologramCreateEvent(@NotNull Hologram hologram, @NotNull CommandSourceStack source) {
        super(hologram);
        this.source = source;
    }

    public @NotNull CommandSourceStack getSource() {
        return source;
    }

    public boolean callEvent() {
        EVENT.invoker().onHologramCreate(this);
        return !isCancelled();
    }
}
