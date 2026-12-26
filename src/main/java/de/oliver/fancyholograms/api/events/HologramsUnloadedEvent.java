package de.oliver.fancyholograms.api.events;

import de.oliver.fancyholograms.api.hologram.Hologram;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public final class HologramsUnloadedEvent {

    public static final Event<Listener> EVENT = EventFactory.createArrayBacked(Listener.class,
            listeners -> event -> {
                for (Listener listener : listeners) {
                    listener.onHologramsUnloaded(event);
                }
            });

    @FunctionalInterface
    public interface Listener {
        void onHologramsUnloaded(@NotNull HologramsUnloadedEvent event);
    }

    private final @NotNull List<Hologram> holograms;

    public HologramsUnloadedEvent(@NotNull List<Hologram> holograms) {
        this.holograms = List.copyOf(holograms);
    }

    public @NotNull List<Hologram> getHolograms() {
        return holograms;
    }

    public void callEvent() {
        EVENT.invoker().onHologramsUnloaded(this);
    }
}
