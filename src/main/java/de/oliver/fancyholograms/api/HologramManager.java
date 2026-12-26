package de.oliver.fancyholograms.api;

import de.oliver.fancyholograms.api.data.HologramData;
import de.oliver.fancyholograms.api.hologram.Hologram;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnmodifiableView;

import java.util.Collection;
import java.util.Optional;

public interface HologramManager {

    @NotNull @UnmodifiableView Collection<Hologram> getHolograms();

    @NotNull @UnmodifiableView Collection<Hologram> getPersistentHolograms();

    @NotNull Optional<Hologram> getHologram(@NotNull String name);

    void addHologram(@NotNull Hologram hologram);

    void removeHologram(@NotNull Hologram hologram);

    @NotNull Optional<Hologram> removeHologram(@NotNull String name);

    @NotNull Hologram create(@NotNull HologramData data);

    void saveHolograms();

    void loadHolograms();

    void loadHolograms(@NotNull String world);

    void reloadHolograms();

    void unloadHolograms();

    void unloadHolograms(@NotNull String world);
}
