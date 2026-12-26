package de.oliver.fancyholograms.api.data.property;

import de.oliver.fancyholograms.api.hologram.Hologram;
import de.oliver.fancyholograms.util.PermissionHelper;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public enum Visibility {
    /**
     * Everybody can see this hologram.
     */
    ALL((player, hologram) -> true),

    /**
     * The player needs permission {@code fancyholograms.viewhologram.<name>} to see this hologram.
     */
    PERMISSION_REQUIRED((player, hologram) ->
            PermissionHelper.hasViewPermission(player, hologram.getData().getName())
    ),

    /**
     * The player needs to be added manually through the API.
     */
    MANUAL(ManualVisibility::canSee);

    private final VisibilityPredicate predicate;

    Visibility(VisibilityPredicate predicate) {
        this.predicate = predicate;
    }

    public static Optional<Visibility> byString(String value) {
        if (value == null) {
            return Optional.empty();
        }
        return Arrays.stream(Visibility.values())
                .filter(visibility -> visibility.name().equalsIgnoreCase(value))
                .findFirst();
    }

    public boolean canSee(ServerPlayer player, Hologram hologram) {
        return this.predicate.canSee(player, hologram);
    }

    @FunctionalInterface
    public interface VisibilityPredicate {
        boolean canSee(ServerPlayer player, Hologram hologram);
    }

    /**
     * Thread-safe handling of {@link Visibility#MANUAL} distant viewers.
     */
    public static final class ManualVisibility {
        private static final ConcurrentHashMap<String, Set<UUID>> distantViewers = new ConcurrentHashMap<>();

        private ManualVisibility() {
        }

        public static boolean canSee(ServerPlayer player, Hologram hologram) {
            Set<UUID> set = distantViewers.get(hologram.getName());
            return hologram.isViewer(player) || (set != null && set.contains(player.getUUID()));
        }

        public static void addDistantViewer(Hologram hologram, UUID uuid) {
            addDistantViewer(hologram.getName(), uuid);
        }

        public static void addDistantViewer(String hologramName, UUID uuid) {
            distantViewers.computeIfAbsent(hologramName, k -> ConcurrentHashMap.newKeySet()).add(uuid);
        }

        public static void removeDistantViewer(Hologram hologram, UUID uuid) {
            removeDistantViewer(hologram.getName(), uuid);
        }

        public static void removeDistantViewer(String hologramName, UUID uuid) {
            Set<UUID> set = distantViewers.get(hologramName);
            if (set != null) {
                set.remove(uuid);
            }
        }

        public static void remove(Hologram hologram) {
            remove(hologram.getName());
        }

        public static void remove(String hologramName) {
            distantViewers.remove(hologramName);
        }

        public static void clear() {
            distantViewers.clear();
        }
    }
}
