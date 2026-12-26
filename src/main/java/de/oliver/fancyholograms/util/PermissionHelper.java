package de.oliver.fancyholograms.util;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/**
 * Permission helper backed by Fabric Permission API v1 (with OP level fallback).
 * Supports LuckPerms and other Fabric permission providers automatically.
 */
public final class PermissionHelper {

    public static final Identifier ADMIN_PERMISSION = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "admin");

    private PermissionHelper() {
    }

    /**
     * Checks a permission node such as {@code "fancyholograms.hologram.create"} on a {@link CommandSourceStack}.
     * Falls back to {@link PermissionLevel#GAMEMASTERS} (OP level 2) when no permission provider overrides it.
     */
    public static boolean hasPermission(@NotNull CommandSourceStack source, @NotNull String permissionNode) {
        Identifier nodeId = toPermissionId(permissionNode);
        if (source.checkPermission(ADMIN_PERMISSION, PermissionLevel.GAMEMASTERS)) {
            return true;
        }
        return source.checkPermission(nodeId, PermissionLevel.GAMEMASTERS);
    }

    public static boolean isAdmin(@NotNull CommandSourceStack source) {
        return source.checkPermission(ADMIN_PERMISSION, PermissionLevel.GAMEMASTERS);
    }

    /**
     * Checks {@code fancyholograms.viewhologram.<name>} for {@code Visibility.PERMISSION_REQUIRED}.
     */
    public static boolean hasViewPermission(@NotNull ServerPlayer player, @NotNull String hologramName) {
        String sanitized = sanitizePath(hologramName);
        Identifier viewNode = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "viewhologram." + sanitized);
        if (player.checkPermission(viewNode, PermissionLevel.GAMEMASTERS)) {
            return true;
        }
        Identifier slashNode = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "viewhologram/" + sanitized);
        return player.checkPermission(slashNode, PermissionLevel.GAMEMASTERS);
    }

    private static @NotNull Identifier toPermissionId(@NotNull String node) {
        String lower = node.toLowerCase(Locale.ROOT).trim();
        if (lower.startsWith("fancyholograms.")) {
            lower = lower.substring("fancyholograms.".length());
        }
        return Identifier.fromNamespaceAndPath(Constants.MOD_ID, sanitizePath(lower));
    }

    private static @NotNull String sanitizePath(@NotNull String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        String lower = raw.toLowerCase(Locale.ROOT);
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '.' || c == '_' || c == '-' || c == '/') {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }
        return sb.isEmpty() ? "unknown" : sb.toString();
    }
}
