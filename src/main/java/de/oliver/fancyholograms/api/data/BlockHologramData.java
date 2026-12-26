package de.oliver.fancyholograms.api.data;

import de.oliver.fancyholograms.api.hologram.HologramType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Objects;

public class BlockHologramData extends DisplayHologramData {

    public static final Block DEFAULT_BLOCK = Blocks.GRASS_BLOCK;

    private Block block = DEFAULT_BLOCK;

    public BlockHologramData(@NotNull String name, @NotNull HologramLocation location) {
        super(name, HologramType.BLOCK, location);
    }

    public @NotNull Block getBlock() {
        return block;
    }

    public @NotNull BlockState getBlockState() {
        return block.defaultBlockState();
    }

    public BlockHologramData setBlock(@NotNull Block block) {
        if (!Objects.equals(this.block, block)) {
            this.block = block;
            setHasChanges(true);
        }
        return this;
    }

    /**
     * Parses either a Minecraft resource ID (e.g. {@code minecraft:diamond_block}, {@code diamond_block})
     * or Paper-style material enum name (e.g. {@code GRASS_BLOCK}).
     */
    public static @Nullable Block parseBlock(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        Identifier id = normalized.contains(":")
                ? Identifier.tryParse(normalized)
                : Identifier.tryBuild(Identifier.DEFAULT_NAMESPACE, normalized);
        if (id == null) {
            return null;
        }
        if (!BuiltInRegistries.BLOCK.containsKey(id)) {
            return null;
        }
        return BuiltInRegistries.BLOCK.getValue(id);
    }

    public @NotNull String getBlockIdString() {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    @Override
    public boolean read(YamlSection section, String name) {
        if (!super.read(section, name)) {
            return false;
        }
        Block parsed = parseBlock(section.getString("block", "grass_block"));
        this.block = parsed != null ? parsed : DEFAULT_BLOCK;
        return true;
    }

    @Override
    public boolean write(YamlSection section, String name) {
        super.write(section, name);
        Identifier key = BuiltInRegistries.BLOCK.getKey(block);
        // Save uppercase path for Paper compatibility when vanilla, full id for modded blocks
        if (Identifier.DEFAULT_NAMESPACE.equals(key.getNamespace())) {
            section.set("block", key.getPath().toUpperCase(Locale.ROOT));
        } else {
            section.set("block", key.toString());
        }
        return true;
    }

    @Override
    public BlockHologramData copy(@NotNull String name) {
        BlockHologramData copy = new BlockHologramData(name, getLocation());
        copy.setBlock(this.getBlock());
        copyCommonDisplayFieldsTo(copy);
        return copy;
    }
}
