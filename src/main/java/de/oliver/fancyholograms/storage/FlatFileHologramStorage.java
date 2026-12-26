package de.oliver.fancyholograms.storage;

import de.oliver.fancyholograms.FancyHolograms;
import de.oliver.fancyholograms.api.HologramStorage;
import de.oliver.fancyholograms.api.data.*;
import de.oliver.fancyholograms.api.hologram.Hologram;
import de.oliver.fancyholograms.api.hologram.HologramType;
import de.oliver.fancyholograms.util.WorldHelper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * YAML flat-file hologram storage stored at {@code config/fancyholograms/holograms.yml}.
 * Uses FancyHolograms v2 schema for seamless compatibility with Paper's {@code holograms.yml}.
 */
public class FlatFileHologramStorage implements HologramStorage {

    private static final ReadWriteLock LOCK = new ReentrantReadWriteLock();
    private final Path hologramsFile;

    public FlatFileHologramStorage(@NotNull Path configDir) {
        this.hologramsFile = configDir.resolve("holograms.yml");
    }

    @Override
    public void saveBatch(@NotNull Collection<Hologram> holograms, boolean override) {
        LOCK.writeLock().lock();
        try {
            YamlSection config = loadRoot();
            if (override) {
                config.set("holograms", new LinkedHashMap<>());
            }
            for (Hologram hologram : holograms) {
                writeHologram(config, hologram);
            }
            writeRoot(config);
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    @Override
    public void save(@NotNull Hologram hologram) {
        LOCK.writeLock().lock();
        try {
            YamlSection config = loadRoot();
            writeHologram(config, hologram);
            writeRoot(config);
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    @Override
    public void delete(@NotNull Hologram hologram) {
        LOCK.writeLock().lock();
        try {
            YamlSection config = loadRoot();
            YamlSection hologramsSection = config.getSection("holograms");
            if (hologramsSection != null) {
                hologramsSection.raw().remove(hologram.getData().getName());
            }
            writeRoot(config);
        } finally {
            LOCK.writeLock().unlock();
        }
    }

    @Override
    public @NotNull Collection<Hologram> loadAll() {
        return readHolograms(null);
    }

    @Override
    public @NotNull Collection<Hologram> loadAll(@Nullable String world) {
        return readHolograms(world);
    }

    private @NotNull List<Hologram> readHolograms(@Nullable String worldFilter) {
        LOCK.readLock().lock();
        try {
            if (!Files.exists(hologramsFile)) {
                return new ArrayList<>(0);
            }

            YamlSection config = loadRoot();
            if (!config.isSection("holograms")) {
                return new ArrayList<>(0);
            }

            int configVersion = config.getInt("version", 2);
            if (configVersion != 2) {
                FancyHolograms.LOGGER.warn("holograms.yml version is {} (expected 2), skipping loading holograms", configVersion);
                return new ArrayList<>(0);
            }

            String normalizedFilter = worldFilter != null ? WorldHelper.normalizeWorldName(worldFilter) : null;
            List<Hologram> holograms = new ArrayList<>();
            YamlSection hologramsSection = config.getSection("holograms");
            if (hologramsSection == null) {
                return holograms;
            }

            for (String name : hologramsSection.getKeys()) {
                YamlSection holoSection = hologramsSection.getSection(name);
                if (holoSection == null) {
                    continue;
                }

                String savedWorld = holoSection.getString("location.world");
                if (normalizedFilter != null && savedWorld != null) {
                    if (!WorldHelper.normalizeWorldName(savedWorld).equalsIgnoreCase(normalizedFilter)) {
                        continue;
                    }
                }

                String typeName = holoSection.getString("type");
                HologramType type = HologramType.getByName(typeName);
                if (type == null) {
                    FancyHolograms.LOGGER.warn("Could not parse HologramType '{}' for hologram '{}'", typeName, name);
                    continue;
                }

                HologramLocation dummyLoc = new HologramLocation("minecraft:overworld", 0, 0, 0);
                DisplayHologramData displayData = switch (type) {
                    case TEXT -> new TextHologramData(name, dummyLoc);
                    case ITEM -> new ItemHologramData(name, dummyLoc);
                    case BLOCK -> new BlockHologramData(name, dummyLoc);
                };

                if (!displayData.read(holoSection, name)) {
                    FancyHolograms.LOGGER.warn("Could not read hologram '{}' - skipping", name);
                    continue;
                }

                Hologram hologram = FancyHolograms.get().getHologramManager().create(displayData);
                holograms.add(hologram);
            }

            return holograms;
        } finally {
            LOCK.readLock().unlock();
        }
    }

    private void writeHologram(@NotNull YamlSection config, @NotNull Hologram hologram) {
        YamlSection hologramsSection = config.getOrCreateSection("holograms");
        String holoName = hologram.getData().getName();
        YamlSection holoSection = hologramsSection.getOrCreateSection(holoName);
        hologram.getData().write(holoSection, holoName);
    }

    private @NotNull YamlSection loadRoot() {
        if (!Files.exists(hologramsFile)) {
            YamlSection fresh = new YamlSection();
            fresh.set("version", 2);
            return fresh;
        }
        try {
            String content = Files.readString(hologramsFile, StandardCharsets.UTF_8);
            if (content.isBlank()) {
                YamlSection fresh = new YamlSection();
                fresh.set("version", 2);
                return fresh;
            }
            Object loaded = createYaml().load(content);
            if (loaded instanceof Map<?, ?> map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> casted = (Map<String, Object>) map;
                return new YamlSection(casted);
            }
        } catch (IOException e) {
            FancyHolograms.LOGGER.error("Failed to read holograms.yml", e);
        }
        YamlSection fallback = new YamlSection();
        fallback.set("version", 2);
        return fallback;
    }

    private void writeRoot(@NotNull YamlSection config) {
        Map<String, Object> ordered = new LinkedHashMap<>();
        ordered.put("version", 2);
        Object hologramsObj = config.raw().get("holograms");
        if (hologramsObj != null) {
            ordered.put("holograms", hologramsObj);
        }

        String dumped = "# FancyHolograms Storage File (version 2 - DO NOT CHANGE version)\n" + createYaml().dump(ordered);
        try {
            Files.createDirectories(hologramsFile.getParent());
            Path tmpFile = hologramsFile.resolveSibling(hologramsFile.getFileName().toString() + ".tmp");
            Files.writeString(tmpFile, dumped, StandardCharsets.UTF_8);
            try {
                Files.move(tmpFile, hologramsFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
                Files.move(tmpFile, hologramsFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            FancyHolograms.LOGGER.error("Failed to save holograms.yml", e);
        }
    }

    private static Yaml createYaml() {
        DumperOptions opts = new DumperOptions();
        opts.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        opts.setPrettyFlow(true);
        opts.setIndent(2);
        opts.setWidth(200);
        return new Yaml(opts);
    }
}
