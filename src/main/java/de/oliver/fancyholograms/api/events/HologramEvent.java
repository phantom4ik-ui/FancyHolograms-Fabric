package de.oliver.fancyholograms.api.events;

import de.oliver.fancyholograms.api.hologram.Hologram;
import org.jetbrains.annotations.NotNull;

public abstract class HologramEvent {

    private final @NotNull Hologram hologram;
    private boolean cancelled = false;

    protected HologramEvent(@NotNull Hologram hologram) {
        this.hologram = hologram;
    }

    public @NotNull Hologram getHologram() {
        return hologram;
    }

    public boolean isCancelled() {
        return cancelled;
    }

    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }
}
