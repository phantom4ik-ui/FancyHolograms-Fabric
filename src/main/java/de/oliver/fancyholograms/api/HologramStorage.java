package de.oliver.fancyholograms.api;

import de.oliver.fancyholograms.api.hologram.Hologram;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;

public interface HologramStorage {

    void saveBatch(@NotNull Collection<Hologram> holograms, boolean override);

    void save(@NotNull Hologram hologram);

    void delete(@NotNull Hologram hologram);

    @NotNull Collection<Hologram> loadAll();

    @NotNull Collection<Hologram> loadAll(@Nullable String world);
}
