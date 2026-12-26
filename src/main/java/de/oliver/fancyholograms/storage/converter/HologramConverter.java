package de.oliver.fancyholograms.storage.converter;

import de.oliver.fancyholograms.api.data.HologramData;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public abstract class HologramConverter {

    public abstract @NotNull String getId();

    public abstract boolean canRunConverter();

    public abstract @NotNull List<String> getConvertableHolograms();

    protected abstract @NotNull List<HologramData> convertHolograms(@NotNull HologramConversionSession session);

    public @NotNull List<HologramData> convert(@NotNull HologramConversionSession session) {
        if (!canRunConverter()) {
            throw new IllegalStateException("Converter '" + getId() + "' cannot run (source directory not found).");
        }
        return convertHolograms(session);
    }
}
