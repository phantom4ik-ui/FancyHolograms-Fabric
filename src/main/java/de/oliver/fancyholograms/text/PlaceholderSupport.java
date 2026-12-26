package de.oliver.fancyholograms.text;

import de.oliver.fancyholograms.FancyHolograms;
import de.oliver.fancyholograms.util.Constants;
import de.oliver.fancyholograms.util.WorldHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

/**
 * Resolves built-in player/server placeholders (e.g. {@code %player_name%}, {@code %online%}, {@code %tps%})
 * and optionally integrates with Patbox's Text Placeholder API ({@code eu.pb4.placeholders.api.Placeholders})
 * when installed on the server.
 */
public final class PlaceholderSupport {

    private static boolean checkedPb4 = false;
    private static Method pb4ParseTextMethod = null;
    private static Method pb4ContextOfPlayerMethod = null;
    private static Method pb4ContextOfServerMethod = null;

    private PlaceholderSupport() {
    }

    public static @NotNull String apply(@NotNull String input, @Nullable ServerPlayer player) {
        if (input.isEmpty() || (!input.contains("%") && !input.contains("{"))) {
            return input;
        }

        String result = input;
        MinecraftServer server = player != null
                ? player.level().getServer()
                : (FancyHolograms.canGet() ? FancyHolograms.get().getServer() : null);

        if (server != null) {
            int online = server.getPlayerCount();
            int maxPlayers = server.getMaxPlayers();
            double mspt = server.getAverageTickTimeNanos() / 1_000_000.0;
            double tps = Math.min(20.0, mspt <= 0.0 ? 20.0 : 1000.0 / Math.max(50.0, mspt));

            result = result
                    .replace("%online%", String.valueOf(online))
                    .replace("%server_online%", String.valueOf(online))
                    .replace("%max_players%", String.valueOf(maxPlayers))
                    .replace("%server_max_players%", String.valueOf(maxPlayers))
                    .replace("%tps%", Constants.DECIMAL_FORMAT.format(tps))
                    .replace("%server_tps%", Constants.DECIMAL_FORMAT.format(tps))
                    .replace("%mspt%", Constants.DECIMAL_FORMAT.format(mspt))
                    .replace("%server_mspt%", Constants.DECIMAL_FORMAT.format(mspt));
        }

        if (player != null) {
            String playerName = player.getGameProfile().name();
            String displayName = player.getDisplayName().getString();
            String worldName = WorldHelper.getWorldName(player.level());
            int ping = player.connection != null ? player.connection.latency() : 0;

            result = result
                    .replace("%player_name%", playerName)
                    .replace("%player%", playerName)
                    .replace("%player_displayname%", displayName)
                    .replace("%player_uuid%", player.getUUID().toString())
                    .replace("%player_world%", worldName)
                    .replace("%world%", worldName)
                    .replace("%player_x%", Constants.DECIMAL_FORMAT.format(player.getX()))
                    .replace("%player_y%", Constants.DECIMAL_FORMAT.format(player.getY()))
                    .replace("%player_z%", Constants.DECIMAL_FORMAT.format(player.getZ()))
                    .replace("%player_ping%", String.valueOf(ping))
                    .replace("%ping%", String.valueOf(ping))
                    .replace("%player_health%", Constants.DECIMAL_FORMAT.format(player.getHealth()))
                    .replace("%player_max_health%", Constants.DECIMAL_FORMAT.format(player.getMaxHealth()))
                    .replace("%player_level%", String.valueOf(player.experienceLevel))
                    .replace("%player_exp_level%", String.valueOf(player.experienceLevel));
        }

        // Optional Text Placeholder API integration (soft reflection)
        if (result.contains("%")) {
            result = applyPb4IfPresent(result, player, server);
        }

        return result;
    }

    private static @NotNull String applyPb4IfPresent(
            @NotNull String text,
            @Nullable ServerPlayer player,
            @Nullable MinecraftServer server
    ) {
        ensurePb4Checked();
        if (pb4ParseTextMethod == null) {
            return text;
        }
        try {
            Object ctx = null;
            if (player != null && pb4ContextOfPlayerMethod != null) {
                ctx = pb4ContextOfPlayerMethod.invoke(null, player);
            } else if (server != null && pb4ContextOfServerMethod != null) {
                ctx = pb4ContextOfServerMethod.invoke(null, server);
            }
            if (ctx != null) {
                Object parsed = pb4ParseTextMethod.invoke(null, Component.literal(text), ctx);
                if (parsed instanceof Component comp) {
                    return comp.getString();
                }
            }
        } catch (Throwable ignored) {
        }
        return text;
    }

    private static void ensurePb4Checked() {
        if (checkedPb4) {
            return;
        }
        checkedPb4 = true;
        try {
            Class<?> placeholdersClass = Class.forName("eu.pb4.placeholders.api.Placeholders");
            Class<?> contextClass = Class.forName("eu.pb4.placeholders.api.PlaceholderContext");
            pb4ParseTextMethod = placeholdersClass.getMethod("parseText", Component.class, contextClass);
            pb4ContextOfPlayerMethod = contextClass.getMethod("of", ServerPlayer.class);
            pb4ContextOfServerMethod = contextClass.getMethod("of", MinecraftServer.class);
        } catch (Throwable ignored) {
            pb4ParseTextMethod = null;
        }
    }
}
