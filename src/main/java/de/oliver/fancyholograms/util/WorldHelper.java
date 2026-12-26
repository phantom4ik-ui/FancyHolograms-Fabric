package de.oliver.fancyholograms.util;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Maps seamlessly between Paper/Bukkit world names ("world", "world_nether", "world_the_end")
 * and Minecraft dimension identifiers ("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end").
 */
public final class WorldHelper {

    private WorldHelper() {
    }

    public static @NotNull String getWorldName(@NotNull ServerLevel level) {
        return level.dimension().identifier().toString();
    }

    public static @NotNull String normalizeWorldName(@Nullable String name) {
        if (name == null || name.isBlank()) {
            return Level.OVERWORLD.identifier().toString();
        }
        String trimmed = name.trim();
        return switch (trimmed.toLowerCase(Locale.ROOT)) {
            case "world", "overworld", "minecraft:overworld" -> Level.OVERWORLD.identifier().toString();
            case "world_nether", "the_nether", "nether", "minecraft:the_nether" -> Level.NETHER.identifier().toString();
            case "world_the_end", "the_end", "end", "minecraft:the_end" -> Level.END.identifier().toString();
            default -> {
                if (trimmed.contains(":")) {
                    yield trimmed.toLowerCase(Locale.ROOT);
                }
                yield Identifier.DEFAULT_NAMESPACE + ":" + trimmed.toLowerCase(Locale.ROOT);
            }
        };
    }

    public static @Nullable Identifier toDimensionId(@Nullable String name) {
        return Identifier.tryParse(normalizeWorldName(name));
    }

    public static @Nullable ServerLevel resolveLevel(@Nullable MinecraftServer server, @Nullable String worldName) {
        if (server == null || worldName == null) {
            return null;
        }
        Identifier id = toDimensionId(worldName);
        if (id != null) {
            ServerLevel direct = server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
            if (direct != null) {
                return direct;
            }
        }
        // Fallback: match by path or exact string
        for (ServerLevel level : server.getAllLevels()) {
            if (matchesWorld(worldName, level)) {
                return level;
            }
        }
        return null;
    }

    public static boolean matchesWorld(@Nullable String worldName, @NotNull ServerLevel level) {
        if (worldName == null) {
            return false;
        }
        String normalized = normalizeWorldName(worldName);
        String levelId = level.dimension().identifier().toString();
        if (levelId.equalsIgnoreCase(normalized)) {
            return true;
        }
        return level.dimension().identifier().getPath().equalsIgnoreCase(worldName.trim());
    }
}
