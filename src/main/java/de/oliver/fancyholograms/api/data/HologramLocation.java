package de.oliver.fancyholograms.api.data;

import de.oliver.fancyholograms.FancyHolograms;
import de.oliver.fancyholograms.util.WorldHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Represents the 3D position, rotation, and dimension of a hologram.
 */
public final class HologramLocation {

    private @NotNull String worldName;
    private double x;
    private double y;
    private double z;
    private float yaw;
    private float pitch;

    public HologramLocation(@NotNull String worldName, double x, double y, double z) {
        this(worldName, x, y, z, 0f, 0f);
    }

    public HologramLocation(@NotNull String worldName, double x, double y, double z, float yaw, float pitch) {
        this.worldName = WorldHelper.normalizeWorldName(worldName);
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    public HologramLocation(@NotNull ServerLevel level, double x, double y, double z, float yaw, float pitch) {
        this(WorldHelper.getWorldName(level), x, y, z, yaw, pitch);
    }

    public static @NotNull HologramLocation fromPlayer(@NotNull ServerPlayer player) {
        return new HologramLocation(
                player.level(),
                player.getX(),
                player.getY(),
                player.getZ(),
                player.getYRot(),
                player.getXRot()
        );
    }

    public @NotNull String getWorldName() {
        return worldName;
    }

    public void setWorldName(@NotNull String worldName) {
        this.worldName = WorldHelper.normalizeWorldName(worldName);
    }

    public @Nullable ServerLevel getLevel() {
        if (!FancyHolograms.canGet()) {
            return null;
        }
        return WorldHelper.resolveLevel(FancyHolograms.get().getServer(), this.worldName);
    }

    public boolean isWorldLoaded() {
        return getLevel() != null;
    }

    public @Nullable Identifier getDimensionId() {
        ServerLevel level = getLevel();
        if (level != null) {
            return level.dimension().identifier();
        }
        return WorldHelper.toDimensionId(this.worldName);
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double z() {
        return z;
    }

    public float getYaw() {
        return yaw;
    }

    public float getPitch() {
        return pitch;
    }

    public void set(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public void setX(double x) {
        this.x = x;
    }

    public void setY(double y) {
        this.y = y;
    }

    public void setZ(double z) {
        this.z = z;
    }

    public void setYaw(float yaw) {
        this.yaw = yaw;
    }

    public void setPitch(float pitch) {
        this.pitch = pitch;
    }

    public @NotNull HologramLocation add(double dx, double dy, double dz) {
        this.x += dx;
        this.y += dy;
        this.z += dz;
        return this;
    }

    public @NotNull Vec3 toVec3() {
        return new Vec3(x, y, z);
    }

    public double distanceSquared(@NotNull HologramLocation other) {
        double dx = this.x - other.x;
        double dy = this.y - other.y;
        double dz = this.z - other.z;
        return dx * dx + dy * dy + dz * dz;
    }

    public double distanceSquared(@NotNull ServerPlayer player) {
        double dx = this.x - player.getX();
        double dy = this.y - player.getY();
        double dz = this.z - player.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    public double distance(@NotNull HologramLocation other) {
        return Math.sqrt(distanceSquared(other));
    }

    public double distance(@NotNull ServerPlayer player) {
        return Math.sqrt(distanceSquared(player));
    }

    public boolean isSameWorld(@NotNull ServerLevel level) {
        ServerLevel myLevel = getLevel();
        if (myLevel != null) {
            return myLevel == level;
        }
        return WorldHelper.matchesWorld(this.worldName, level);
    }

    public @NotNull HologramLocation copy() {
        return new HologramLocation(worldName, x, y, z, yaw, pitch);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof HologramLocation that)) return false;
        return Double.compare(that.x, x) == 0
                && Double.compare(that.y, y) == 0
                && Double.compare(that.z, z) == 0
                && Float.compare(that.yaw, yaw) == 0
                && Float.compare(that.pitch, pitch) == 0
                && Objects.equals(worldName, that.worldName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(worldName, x, y, z, yaw, pitch);
    }
}
