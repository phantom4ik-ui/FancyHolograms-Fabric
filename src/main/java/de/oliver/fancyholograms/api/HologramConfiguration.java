package de.oliver.fancyholograms.api;

import org.jetbrains.annotations.NotNull;

public interface HologramConfiguration {

    void reload(@NotNull FancyHologramsPlugin plugin);

    boolean isAutosaveEnabled();

    int getAutosaveInterval();

    boolean isSaveOnChangedEnabled();

    @NotNull String getLogLevel();

    boolean isHologramLoadLogging();

    boolean areVersionNotificationsEnabled();

    int getDefaultVisibilityDistance();

    boolean isRegisterCommands();

    int getUpdateVisibilityInterval();

    int getHologramUpdateInterval();

    boolean isTextCacheEnabled();

    boolean isRefreshHologramsOnLocaleChangeEnabled();
}
