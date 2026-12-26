package de.oliver.fancyholograms.storage.converter;

import de.oliver.fancyholograms.api.data.HologramData;
import de.oliver.fancyholograms.api.data.HologramLocation;
import de.oliver.fancyholograms.api.data.ItemHologramData;
import de.oliver.fancyholograms.api.data.TextHologramData;
import de.oliver.fancyholograms.api.data.YamlSection;
import de.oliver.fancyholograms.text.MessageHelper;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.yaml.snakeyaml.Yaml;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

/**
 * Converts DecentHolograms YAML files from {@code ./plugins/DecentHolograms/holograms/}
 * or {@code ./config/DecentHolograms/holograms/} into FancyHolograms data.
 */
public class DecentHologramsConverter extends HologramConverter {

    private static final float VANILLA_PIXEL_BLOCK_SIZE = 0.0625f;
    private static final float TEXT_DISPLAY_PIXEL = VANILLA_PIXEL_BLOCK_SIZE / 3f;
    private static final float TEXT_DISPLAY_LINE_HEIGHT = TEXT_DISPLAY_PIXEL * 14f;
    private static final String PROCESS_ICONS_FLAG = "--processIcons";
    private static final String ICON_PREFIX = "#ICON: ";

    private static final List<File> SEARCH_DIRS = List.of(
            new File("./plugins/DecentHolograms/holograms/"),
            new File("./config/DecentHolograms/holograms/")
    );

    private @Nullable File resolveSourceDir() {
        for (File dir : SEARCH_DIRS) {
            if (dir.exists() && dir.isDirectory()) {
                return dir;
            }
        }
        return null;
    }

    @Override
    public @NotNull String getId() {
        return "DecentHolograms";
    }

    @Override
    public boolean canRunConverter() {
        return resolveSourceDir() != null;
    }

    @Override
    public @NotNull List<String> getConvertableHolograms() {
        File dir = resolveSourceDir();
        if (dir == null) {
            return Collections.emptyList();
        }
        File[] files = dir.listFiles((d, name) -> name.endsWith(".yml"));
        if (files == null || files.length == 0) {
            return Collections.emptyList();
        }
        return Arrays.stream(files)
                .map(file -> file.getName().replace(".yml", ""))
                .toList();
    }

    @Override
    protected @NotNull List<HologramData> convertHolograms(@NotNull HologramConversionSession spec) {
        boolean processIcons = Arrays.stream(spec.getAdditionalArguments())
                .anyMatch(arg -> arg.equalsIgnoreCase(PROCESS_ICONS_FLAG));

        if (processIcons) {
            MessageHelper.warning(spec.getInvoker(), "--processIcons argument is experimental and may produce unexpected results.");
        } else {
            MessageHelper.info(spec.getInvoker(), "Any lines containing an #ICON will be removed. You may run with --processIcons to attempt conversion.");
        }

        List<String> targets = getConvertableHolograms().stream()
                .filter(id -> spec.getTarget().matches(id))
                .toList();

        if (targets.isEmpty()) {
            throw new RuntimeException("The provided target matches no holograms.");
        }

        List<HologramData> converted = new ArrayList<>();
        for (String id : targets) {
            List<HologramData> results = convertSingle(id, processIcons);
            if (results.isEmpty()) {
                spec.logUnsuccessfulConversion(id, "Unable to convert this hologram, there is no convertable content.");
            } else {
                spec.logSuccessfulConversion(id, results);
            }
            converted.addAll(results);
        }
        return converted;
    }

    @SuppressWarnings("unchecked")
    private @NotNull List<HologramData> convertSingle(@NotNull String hologramId, boolean processIcons) {
        File dir = Objects.requireNonNull(resolveSourceDir());
        File file = dir.toPath().resolve(hologramId.endsWith(".yml") ? hologramId : hologramId + ".yml").toFile();
        if (!file.exists() || !file.canRead()) {
            throw new RuntimeException("File does not exist or is not readable: " + file.getName());
        }

        YamlSection data;
        try {
            Object loaded = new Yaml().load(Files.readString(file.toPath(), StandardCharsets.UTF_8));
            if (!(loaded instanceof Map<?, ?> map)) {
                throw new RuntimeException("No data could be read from " + file.getName());
            }
            data = new YamlSection((Map<String, Object>) map);
        } catch (IOException e) {
            throw new RuntimeException("Failed to read " + file.getName() + ": " + e.getMessage());
        }

        HologramLocation location = parseLocation(data.getString("location"));
        double displayRange = data.getDouble("display-range", 20);
        int updateInterval = data.getInt("update-interval", -1);

        List<Map<String, Object>> pages = data.getMapList("pages");
        if (pages.isEmpty()) {
            throw new RuntimeException("There are no pages for " + hologramId);
        }

        Object rawLines = pages.getFirst().get("lines");
        if (!(rawLines instanceof List<?> linesList)) {
            throw new RuntimeException("The first page for " + hologramId + " has no lines.");
        }

        List<Map<String, Object>> firstPageSections = new ArrayList<>();
        for (Object item : linesList) {
            if (item instanceof Map<?, ?> m) {
                firstPageSections.add((Map<String, Object>) m);
            }
        }

        List<String> lines = firstPageSections.stream()
                .map(line -> line.get("content") instanceof String s ? s : "")
                .map(line -> !processIcons && line.startsWith(ICON_PREFIX) ? "" : line)
                .toList();

        TextHologramData hologram = new TextHologramData(hologramId, location);
        hologram.setText(lines);
        hologram.setTextShadow(true);
        hologram.setTextUpdateInterval(updateInterval > 0 ? updateInterval * 50 : -1);
        hologram.setVisibilityDistance((int) displayRange);
        hologram.setBillboard(Display.BillboardConstraints.VERTICAL);
        hologram.setPersistent(true);

        if (processIcons) {
            return convertSplitLines(hologram, firstPageSections);
        }
        return List.of(hologram);
    }

    private @NotNull List<HologramData> convertSplitLines(@NotNull TextHologramData base, @NotNull List<Map<String, Object>> lines) {
        List<HologramData> stack = new ArrayList<>();
        List<String> finalBaseLines = new ArrayList<>();
        stack.add(base);

        int subTypes = 0;
        float currentYOffset = 0f;
        float totalHeight = 0f;

        for (Map<String, Object> entry : lines) {
            Object contentEntry = entry.get("content");
            if (!(contentEntry instanceof String line)) continue;

            if (line.startsWith(ICON_PREFIX)) {
                String matStr = line.substring(ICON_PREFIX.length()).trim();
                Item item = ItemHologramData.parseItem(matStr);
                if (item == null) {
                    item = Items.APPLE;
                }

                String formattedId = String.format("%s_icon_%s", base.getName(), subTypes++);
                ItemHologramData data = new ItemHologramData(formattedId, base.getLocation());
                data.setItemStack(new ItemStack(item));
                data.setBillboard(Display.BillboardConstraints.VERTICAL);
                data.setScale(new Vector3f(0.45f, 0.45f, 0.45f));
                data.setTranslation(new Vector3f(0f, currentYOffset, 0f));
                data.setVisibilityDistance(base.getVisibilityDistance());
                data.setPersistent(true);

                float h = TEXT_DISPLAY_LINE_HEIGHT + 0.12f;
                currentYOffset += h;
                totalHeight += h;
                finalBaseLines.add("&r");
                finalBaseLines.add("&r");
                stack.add(data);
            } else {
                finalBaseLines.add(line);
                currentYOffset += TEXT_DISPLAY_LINE_HEIGHT;
                totalHeight += TEXT_DISPLAY_LINE_HEIGHT;
            }
        }

        base.setText(finalBaseLines);
        for (HologramData holo : stack) {
            if (holo instanceof ItemHologramData itemHolo) {
                Vector3f t = itemHolo.getTranslation();
                itemHolo.setTranslation(new Vector3f(t.x, totalHeight - t.y - 0.25f, t.z));
            }
        }
        return stack;
    }

    private static @NotNull HologramLocation parseLocation(@Nullable String location) {
        Objects.requireNonNull(location, "Location cannot be empty!");
        String[] split = location.split(":");
        if (split.length != 4) {
            throw new IllegalStateException("Invalid DecentHolograms location format: " + location);
        }
        String world = split[0];
        double x = Double.parseDouble(split[1]);
        double y = Double.parseDouble(split[2]);
        double z = Double.parseDouble(split[3]);
        return new HologramLocation(world, x, y, z);
    }
}
