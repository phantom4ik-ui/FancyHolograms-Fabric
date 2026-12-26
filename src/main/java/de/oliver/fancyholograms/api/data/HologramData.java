package de.oliver.fancyholograms.api.data;

import de.oliver.fancyholograms.FancyHolograms;
import de.oliver.fancyholograms.api.FancyHologramsPlugin;
import de.oliver.fancyholograms.api.data.property.Visibility;
import de.oliver.fancyholograms.api.hologram.HologramType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;

public class HologramData implements YamlData {

    public static final int DEFAULT_VISIBILITY_DISTANCE = -1;
    public static final Visibility DEFAULT_VISIBILITY = Visibility.ALL;
    public static final boolean DEFAULT_IS_VISIBLE = true;
    public static final boolean DEFAULT_PERSISTENCE = true;

    private final String name;
    private final HologramType type;
    private HologramLocation location;
    private boolean hasChanges;
    private int visibilityDistance = DEFAULT_VISIBILITY_DISTANCE;
    private Visibility visibility = DEFAULT_VISIBILITY;
    private boolean persistent = DEFAULT_PERSISTENCE;
    private @Nullable String linkedNpcName;

    public HologramData(@NotNull String name, @NotNull HologramType type, @NotNull HologramLocation location) {
        this.name = name;
        this.type = type;
        this.location = location.copy();
    }

    public @NotNull String getName() {
        return name;
    }

    public @NotNull HologramType getType() {
        return type;
    }

    public @NotNull HologramLocation getLocation() {
        return location.copy();
    }

    public HologramData setLocation(@Nullable HologramLocation location) {
        this.location = location != null ? location.copy() : null;
        setHasChanges(true);
        return this;
    }

    public final boolean hasChanges() {
        return hasChanges;
    }

    public final void setHasChanges(boolean hasChanges) {
        this.hasChanges = hasChanges;
    }

    public int getVisibilityDistance() {
        if (visibilityDistance > 0) {
            return visibilityDistance;
        }
        return FancyHologramsPlugin.get().getHologramConfiguration().getDefaultVisibilityDistance();
    }

    public int getRawVisibilityDistance() {
        return visibilityDistance;
    }

    public HologramData setVisibilityDistance(int visibilityDistance) {
        this.visibilityDistance = visibilityDistance;
        setHasChanges(true);
        return this;
    }

    public @NotNull Visibility getVisibility() {
        return this.visibility;
    }

    public HologramData setVisibility(@NotNull Visibility visibility) {
        if (!Objects.equals(this.visibility, visibility)) {
            this.visibility = visibility;
            setHasChanges(true);

            if (this.visibility == Visibility.MANUAL) {
                Visibility.ManualVisibility.remove(this.name);
            }
        }
        return this;
    }

    public boolean isPersistent() {
        return persistent;
    }

    public HologramData setPersistent(boolean persistent) {
        this.persistent = persistent;
        return this;
    }

    public @Nullable String getLinkedNpcName() {
        return linkedNpcName;
    }

    public HologramData setLinkedNpcName(@Nullable String linkedNpcName) {
        if (!Objects.equals(this.linkedNpcName, linkedNpcName)) {
            this.linkedNpcName = linkedNpcName;
            setHasChanges(true);
        }
        return this;
    }

    @Override
    public boolean read(YamlSection section, String name) {
        String worldName = section.getString("location.world", "minecraft:overworld");
        double x = section.getDouble("location.x", 0.0);
        double y = section.getDouble("location.y", 0.0);
        double z = section.getDouble("location.z", 0.0);
        float yaw = (float) section.getDouble("location.yaw", 0.0);
        float pitch = (float) section.getDouble("location.pitch", 0.0);

        location = new HologramLocation(worldName, x, y, z, yaw, pitch);
        if (!location.isWorldLoaded()) {
            FancyHolograms.LOGGER.warn("Could not load hologram '{}', because the world '{}' is not loaded", name, worldName);
            return false;
        }

        visibilityDistance = section.getInt("visibility_distance", DEFAULT_VISIBILITY_DISTANCE);
        visibility = Optional.ofNullable(section.getString("visibility"))
                .flatMap(Visibility::byString)
                .orElseGet(() -> {
                    boolean visibleByDefault = section.getBoolean("visible_by_default", DEFAULT_IS_VISIBLE);
                    return visibleByDefault ? Visibility.ALL : Visibility.PERMISSION_REQUIRED;
                });
        persistent = section.getBoolean("persistent", DEFAULT_PERSISTENCE);
        linkedNpcName = section.getString("linkedNpc");
        return true;
    }

    @Override
    public boolean write(YamlSection section, String name) {
        section.set("type", type.name());
        section.set("location.world", location.getWorldName());
        section.set("location.x", location.x());
        section.set("location.y", location.y());
        section.set("location.z", location.z());
        section.set("location.yaw", (double) location.getYaw());
        section.set("location.pitch", (double) location.getPitch());

        section.set("visibility_distance", visibilityDistance);
        section.set("visibility", visibility.name());
        section.set("persistent", persistent);
        section.set("linkedNpc", linkedNpcName);
        return true;
    }

    public HologramData copy(@NotNull String name) {
        return new HologramData(name, type, this.getLocation())
                .setVisibilityDistance(this.visibilityDistance)
                .setVisibility(this.getVisibility())
                .setPersistent(this.isPersistent())
                .setLinkedNpcName(this.getLinkedNpcName());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof HologramData that)) return false;
        return Objects.equals(name, that.name) && type == that.type;
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, type);
    }
}
