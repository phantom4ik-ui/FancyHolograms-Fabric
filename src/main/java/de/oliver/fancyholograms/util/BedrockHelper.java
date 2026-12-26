package de.oliver.fancyholograms.util;

import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * Optional soft-hook into GeyserMC Floodgate API (if installed on the server)
 * to support the {@code disable-holograms-for-bedrock-players} feature flag.
 */
public final class BedrockHelper {

    private static boolean checked = false;
    private static Object floodgateApiInstance = null;
    private static Method isFloodgatePlayerMethod = null;

    private BedrockHelper() {
    }

    public static boolean isFloodgateLoaded() {
        ensureChecked();
        return floodgateApiInstance != null && isFloodgatePlayerMethod != null;
    }

    public static boolean isBedrockPlayer(@NotNull ServerPlayer player) {
        return isBedrockPlayer(player.getUUID());
    }

    public static boolean isBedrockPlayer(@NotNull UUID uuid) {
        ensureChecked();
        if (floodgateApiInstance == null || isFloodgatePlayerMethod == null) {
            return false;
        }
        try {
            Object result = isFloodgatePlayerMethod.invoke(floodgateApiInstance, uuid);
            return Boolean.TRUE.equals(result);
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void ensureChecked() {
        if (checked) {
            return;
        }
        checked = true;
        try {
            Class<?> apiClass = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
            Method getInstance = apiClass.getMethod("getInstance");
            floodgateApiInstance = getInstance.invoke(null);
            isFloodgatePlayerMethod = apiClass.getMethod("isFloodgatePlayer", UUID.class);
        } catch (Throwable ignored) {
            floodgateApiInstance = null;
            isFloodgatePlayerMethod = null;
        }
    }
}
