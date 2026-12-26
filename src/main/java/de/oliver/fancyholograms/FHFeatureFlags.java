package de.oliver.fancyholograms;

import de.oliver.fancyholograms.api.data.YamlSection;
import org.jetbrains.annotations.NotNull;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class FHFeatureFlags {

    public static final FeatureFlag DISABLE_HOLOGRAMS_FOR_BEDROCK_PLAYERS =
            new FeatureFlag("disable-holograms-for-bedrock-players", false);

    private FHFeatureFlags() {
    }

    public static void load(@NotNull Path configDir) {
        Path file = configDir.resolve("featureFlags.yml");
        try {
            Files.createDirectories(configDir);
            Yaml yaml = createYaml();
            YamlSection root;
            if (Files.exists(file)) {
                Object loaded = yaml.load(Files.readString(file, StandardCharsets.UTF_8));
                @SuppressWarnings("unchecked")
                Map<String, Object> map = loaded instanceof Map<?, ?> m ? (Map<String, Object>) m : new LinkedHashMap<>();
                root = new YamlSection(map);
            } else {
                root = new YamlSection();
            }

            boolean disableBedrock = root.getBoolean("feature-flags." + DISABLE_HOLOGRAMS_FOR_BEDROCK_PLAYERS.getName(), false);
            DISABLE_HOLOGRAMS_FOR_BEDROCK_PLAYERS.setEnabled(disableBedrock);
            root.set("feature-flags." + DISABLE_HOLOGRAMS_FOR_BEDROCK_PLAYERS.getName(), disableBedrock);

            String header = "# FancyHolograms Feature Flags\n";
            Files.writeString(file, header + yaml.dump(root.raw()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            FancyHolograms.LOGGER.warn("Failed to load featureFlags.yml", e);
        }
    }

    private static Yaml createYaml() {
        DumperOptions opts = new DumperOptions();
        opts.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        opts.setPrettyFlow(true);
        opts.setIndent(2);
        return new Yaml(opts);
    }

    public static final class FeatureFlag {
        private final String name;
        private volatile boolean enabled;

        public FeatureFlag(@NotNull String name, boolean defaultValue) {
            this.name = name;
            this.enabled = defaultValue;
        }

        public @NotNull String getName() {
            return name;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
    }
}
