package de.oliver.fancyholograms.storage.converter;

import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class FHConversionRegistry {

    private static final Map<String, HologramConverter> CONVERTERS = new ConcurrentHashMap<>();

    private FHConversionRegistry() {
    }

    public static void registerBuiltInConverters() {
        register(new DecentHologramsConverter());
    }

    public static void register(@NotNull HologramConverter converter) {
        CONVERTERS.put(converter.getId().toLowerCase(Locale.ROOT), converter);
    }

    public static @NotNull Optional<HologramConverter> getConverterById(@NotNull String id) {
        return Optional.ofNullable(CONVERTERS.get(id.toLowerCase(Locale.ROOT)));
    }

    public static @NotNull List<String> getAllUsableConverterIds() {
        return CONVERTERS.values().stream()
                .filter(HologramConverter::canRunConverter)
                .map(HologramConverter::getId)
                .toList();
    }

    public static @NotNull List<String> getAllConverterIds() {
        return CONVERTERS.values().stream()
                .map(HologramConverter::getId)
                .toList();
    }
}
