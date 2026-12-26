package de.oliver.fancyholograms.api.data;

import com.mojang.serialization.JsonOps;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import de.oliver.fancyholograms.FancyHolograms;
import de.oliver.fancyholograms.api.hologram.HologramType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class ItemHologramData extends DisplayHologramData {

    private static final Gson GSON = new Gson();
    public static final ItemStack DEFAULT_ITEM = new ItemStack(Items.APPLE);

    private ItemStack item = DEFAULT_ITEM.copy();

    public ItemHologramData(@NotNull String name, @NotNull HologramLocation location) {
        super(name, HologramType.ITEM, location);
    }

    public @NotNull ItemStack getItemStack() {
        return item.copy();
    }

    public ItemHologramData setItemStack(@NotNull ItemStack item) {
        if (!ItemStack.matches(this.item, item)) {
            this.item = item.copy();
            setHasChanges(true);
        }
        return this;
    }

    public static @Nullable Item parseItem(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        Identifier id = normalized.contains(":")
                ? Identifier.tryParse(normalized)
                : Identifier.tryBuild(Identifier.DEFAULT_NAMESPACE, normalized);
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) {
            return null;
        }
        return BuiltInRegistries.ITEM.getValue(id);
    }

    @Override
    public boolean read(YamlSection section, String name) {
        if (!super.read(section, name)) {
            return false;
        }

        // First try full JSON-serialized ItemStack (preserves all data components, enchants, custom model data, etc.)
        String jsonStr = section.getString("item_json");
        if (jsonStr != null && !jsonStr.isBlank()) {
            ItemStack decoded = decodeFromJson(jsonStr);
            if (decoded != null && !decoded.isEmpty()) {
                this.item = decoded;
                return true;
            }
        }

        // Fallback: Paper/Bukkit YAML map {type: DIAMOND_SWORD, amount: 1} or plain string item ID
        Object raw = section.get("item");
        if (raw instanceof String str) {
            Item parsed = parseItem(str);
            this.item = parsed != null ? new ItemStack(parsed) : DEFAULT_ITEM.copy();
        } else if (raw instanceof Map<?, ?> map) {
            Object typeObj = map.get("type");
            if (typeObj == null) {
                typeObj = map.get("id");
            }
            Item parsed = typeObj != null ? parseItem(String.valueOf(typeObj)) : null;
            int amount = 1;
            Object amountObj = map.get("amount");
            if (amountObj == null) {
                amountObj = map.get("count");
            }
            if (amountObj instanceof Number n) {
                amount = Math.max(1, n.intValue());
            }
            this.item = parsed != null ? new ItemStack(parsed, amount) : DEFAULT_ITEM.copy();
        } else {
            this.item = DEFAULT_ITEM.copy();
        }

        return true;
    }

    @Override
    public boolean write(YamlSection section, String name) {
        super.write(section, name);
        Identifier key = BuiltInRegistries.ITEM.getKey(item.getItem());
        section.set("item", Identifier.DEFAULT_NAMESPACE.equals(key.getNamespace())
                ? key.getPath().toUpperCase(Locale.ROOT)
                : key.toString());

        String encoded = encodeToJson(item);
        section.set("item_json", encoded);
        return true;
    }

    private static @Nullable String encodeToJson(@NotNull ItemStack stack) {
        if (stack.isEmpty() || !FancyHolograms.canGet()) {
            return null;
        }
        MinecraftServer server = FancyHolograms.get().getServer();
        var ops = server != null
                ? server.registryAccess().createSerializationContext(JsonOps.INSTANCE)
                : JsonOps.INSTANCE;
        return ItemStack.CODEC.encodeStart(ops, stack)
                .result()
                .map(GSON::toJson)
                .orElse(null);
    }

    private static @Nullable ItemStack decodeFromJson(@NotNull String json) {
        if (!FancyHolograms.canGet()) {
            return null;
        }
        try {
            JsonElement elem = GSON.fromJson(json, JsonElement.class);
            MinecraftServer server = FancyHolograms.get().getServer();
            var ops = server != null
                    ? server.registryAccess().createSerializationContext(JsonOps.INSTANCE)
                    : JsonOps.INSTANCE;
            return ItemStack.CODEC.parse(ops, elem).result().orElse(null);
        } catch (Exception ignored) {
            return null;
        }
    }

    @Override
    public ItemHologramData copy(@NotNull String name) {
        ItemHologramData copy = new ItemHologramData(name, getLocation());
        copy.setItemStack(this.getItemStack());
        copyCommonDisplayFieldsTo(copy);
        return copy;
    }
}
