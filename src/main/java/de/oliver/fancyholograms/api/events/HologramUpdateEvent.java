package de.oliver.fancyholograms.api.events;

import de.oliver.fancyholograms.api.data.HologramData;
import de.oliver.fancyholograms.api.hologram.Hologram;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.commands.CommandSourceStack;
import org.jetbrains.annotations.NotNull;

public final class HologramUpdateEvent extends HologramEvent {

    public static final Event<Listener> EVENT = EventFactory.createArrayBacked(Listener.class,
            listeners -> event -> {
                for (Listener listener : listeners) {
                    listener.onHologramUpdate(event);
                }
            });

    @FunctionalInterface
    public interface Listener {
        void onHologramUpdate(@NotNull HologramUpdateEvent event);
    }

    public enum HologramModification {
        TEXT,
        POSITION,
        SCALE,
        TRANSLATION,
        BILLBOARD,
        BACKGROUND,
        TEXT_SHADOW,
        TEXT_ALIGNMENT,
        SEE_THROUGH,
        SHADOW_RADIUS,
        SHADOW_STRENGTH,
        UPDATE_TEXT_INTERVAL,
        UPDATE_VISIBILITY_DISTANCE
    }

    private final @NotNull CommandSourceStack source;
    private final @NotNull HologramData updatedData;
    private final @NotNull HologramModification modification;

    public HologramUpdateEvent(
            @NotNull Hologram hologram,
            @NotNull CommandSourceStack source,
            @NotNull HologramData updatedData,
            @NotNull HologramModification modification
    ) {
        super(hologram);
        this.source = source;
        this.updatedData = updatedData;
        this.modification = modification;
    }

    public @NotNull CommandSourceStack getSource() {
        return source;
    }

    public @NotNull HologramData getUpdatedData() {
        return updatedData;
    }

    public @NotNull HologramModification getModification() {
        return modification;
    }

    public boolean callEvent() {
        EVENT.invoker().onHologramUpdate(this);
        return !isCancelled();
    }
}
