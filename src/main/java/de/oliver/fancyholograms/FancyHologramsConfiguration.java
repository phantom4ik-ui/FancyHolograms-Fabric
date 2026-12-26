package de.oliver.fancyholograms;

import de.oliver.fancyholograms.api.FancyHologramsPlugin;
import de.oliver.fancyholograms.api.HologramConfiguration;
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

/**
 * YAML configuration manager matching FancyHolograms 2.13.0 schema.
 */
public final class FancyHologramsConfiguration implements HologramConfiguration {

    private static final int LATEST_CONFIG_VERSION = 1;

    private static final String CONFIG_VERSION = "config_version";
    private static final String CONFIG_AUTOSAVE_ENABLED = "saving.autosave.enabled";
    private static final String CONFIG_AUTOSAVE_INTERVAL = "saving.autosave.interval";
    private static final String CONFIG_SAVE_ON_CHANGED = "saving.save_on_changed";
    private static final String CONFIG_LOG_LEVEL = "logging.log_level";
    private static final String CONFIG_LOG_ON_WORLD_LOAD = "logging.log_on_world_load";
    private static final String CONFIG_VERSION_NOTIFICATIONS = "logging.version_notifications";
    private static final String CONFIG_VISIBILITY_DISTANCE = "visibility_distance";
    private static final String CONFIG_REGISTER_COMMANDS = "register_commands";
    private static final String CONFIG_UPDATE_VISIBILITY_INTERVAL = "update_visibility_interval";
    private static final String CONFIG_HOLOGRAM_UPDATE_INTERVAL = "performance.hologram_update_interval_ms";
    private static final String CONFIG_CACHE_HOLOGRAM_TEXT = "performance.cache_hologram_text";
    private static final String CONFIG_REFRESH_HOLOGRAMS_ON_LOCALE_CHANGE = "refresh_holograms_on_locale_change";

    private boolean autosaveEnabled = true;
    private int autosaveInterval = 15;
    private boolean saveOnChangedEnabled = true;
    private String logLevel = "INFO";
    private boolean hologramLoadLogging = true;
    private boolean versionNotifs = true;
    private int defaultVisibilityDistance = 20;
    private boolean registerCommands = true;
    private int updateVisibilityInterval = 100;
    private int hologramUpdateInterval = 1000;
    private boolean textCacheEnabled = true;
    private boolean refreshHologramsOnLocaleChange = true;

    @Override
    public synchronized void reload(@NotNull FancyHologramsPlugin plugin) {
        Path configDir = plugin.getConfigDirectory();
        Path configFile = configDir.resolve("config.yml");
        try {
            Files.createDirectories(configDir);
            Yaml yaml = createYaml();
            YamlSection root;

            if (Files.exists(configFile)) {
                String content = Files.readString(configFile, StandardCharsets.UTF_8);
                Object loaded = yaml.load(content);
                @SuppressWarnings("unchecked")
                Map<String, Object> map = loaded instanceof Map<?, ?> m ? (Map<String, Object>) m : new LinkedHashMap<>();
                root = new YamlSection(map);
            } else {
                root = new YamlSection();
            }

            // Read with defaults
            autosaveEnabled = root.getBoolean(CONFIG_AUTOSAVE_ENABLED, true);
            autosaveInterval = Math.max(1, root.getInt(CONFIG_AUTOSAVE_INTERVAL, 15));
            saveOnChangedEnabled = root.getBoolean(CONFIG_SAVE_ON_CHANGED, true);

            logLevel = root.getString(CONFIG_LOG_LEVEL, "INFO");
            hologramLoadLogging = root.getBoolean(CONFIG_LOG_ON_WORLD_LOAD, true);
            versionNotifs = root.getBoolean(CONFIG_VERSION_NOTIFICATIONS, true);

            defaultVisibilityDistance = Math.max(1, root.getInt(CONFIG_VISIBILITY_DISTANCE, 20));
            registerCommands = root.getBoolean(CONFIG_REGISTER_COMMANDS, true);
            updateVisibilityInterval = Math.max(1, root.getInt(CONFIG_UPDATE_VISIBILITY_INTERVAL, 100));

            hologramUpdateInterval = Math.max(50, root.getInt(CONFIG_HOLOGRAM_UPDATE_INTERVAL, 1000));
            textCacheEnabled = root.getBoolean(CONFIG_CACHE_HOLOGRAM_TEXT, true);
            refreshHologramsOnLocaleChange = root.getBoolean(CONFIG_REFRESH_HOLOGRAMS_ON_LOCALE_CHANGE, true);

            // Persist canonical config with helpful comments
            String rendered = renderConfigYaml();
            Files.writeString(configFile, rendered, StandardCharsets.UTF_8);
        } catch (IOException e) {
            plugin.getLogger().error("Failed to load or save config.yml", e);
        }
    }

    private String renderConfigYaml() {
        return """
                # FancyHolograms-Fabric Configuration (compatible with FancyHolograms 2.13.0)
                config_version: %d # Config version, do not modify.

                saving:
                  autosave:
                    enabled: %s # Whether autosave is enabled.
                    interval: %d # The interval at which autosave is performed in minutes.
                  save_on_changed: %s # Whether holograms are saved immediately when changed.

                logging:
                  log_level: %s # Log level (DEBUG, INFO, WARN, ERROR).
                  log_on_world_load: %s # Whether hologram loading is logged on world load.
                  version_notifications: %s # Whether version update notifications are enabled.

                # Default visibility distance for holograms (in blocks).
                visibility_distance: %d

                # Whether commands (/hologram, /fancyholograms) should be registered.
                register_commands: %s

                # Interval at which hologram visibility is updated (in ticks, 20 ticks = 1 second).
                update_visibility_interval: %d

                # Refresh holograms for a player when they change their client language.
                refresh_holograms_on_locale_change: %s

                performance:
                  # Interval for flushing queued hologram updates (in milliseconds).
                  hologram_update_interval_ms: %d
                  # Cache formatted text components per player when updateTextInterval is disabled.
                  cache_hologram_text: %s
                """.formatted(
                LATEST_CONFIG_VERSION,
                autosaveEnabled,
                autosaveInterval,
                saveOnChangedEnabled,
                logLevel,
                hologramLoadLogging,
                versionNotifs,
                defaultVisibilityDistance,
                registerCommands,
                updateVisibilityInterval,
                refreshHologramsOnLocaleChange,
                hologramUpdateInterval,
                textCacheEnabled
        );
    }

    private static Yaml createYaml() {
        DumperOptions opts = new DumperOptions();
        opts.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        opts.setPrettyFlow(true);
        opts.setIndent(2);
        return new Yaml(opts);
    }

    @Override
    public boolean isAutosaveEnabled() {
        return autosaveEnabled;
    }

    @Override
    public int getAutosaveInterval() {
        return autosaveInterval;
    }

    @Override
    public boolean isSaveOnChangedEnabled() {
        return saveOnChangedEnabled;
    }

    @Override
    public @NotNull String getLogLevel() {
        return logLevel != null ? logLevel : "INFO";
    }

    @Override
    public boolean isHologramLoadLogging() {
        return hologramLoadLogging;
    }

    @Override
    public boolean areVersionNotificationsEnabled() {
        return versionNotifs;
    }

    @Override
    public int getDefaultVisibilityDistance() {
        return defaultVisibilityDistance;
    }

    @Override
    public boolean isRegisterCommands() {
        return registerCommands;
    }

    @Override
    public int getUpdateVisibilityInterval() {
        return updateVisibilityInterval;
    }

    @Override
    public int getHologramUpdateInterval() {
        return hologramUpdateInterval;
    }

    @Override
    public boolean isTextCacheEnabled() {
        return textCacheEnabled;
    }

    @Override
    public boolean isRefreshHologramsOnLocaleChangeEnabled() {
        return refreshHologramsOnLocaleChange;
    }
}
