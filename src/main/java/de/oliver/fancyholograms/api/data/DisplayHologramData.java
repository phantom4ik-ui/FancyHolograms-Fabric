package de.oliver.fancyholograms.api.data;

import de.oliver.fancyholograms.api.hologram.HologramType;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Locale;
import java.util.Objects;

public class DisplayHologramData extends HologramData {

    public static final Display.BillboardConstraints DEFAULT_BILLBOARD = Display.BillboardConstraints.CENTER;
    public static final Vector3f DEFAULT_SCALE = new Vector3f(1, 1, 1);
    public static final Vector3f DEFAULT_TRANSLATION = new Vector3f(0, 0, 0);
    public static final float DEFAULT_SHADOW_RADIUS = 0.0f;
    public static final float DEFAULT_SHADOW_STRENGTH = 1.0f;
    public static final int DEFAULT_INTERPOLATION_DURATION = 0;

    private Display.BillboardConstraints billboard = DEFAULT_BILLBOARD;
    private Vector3f scale = new Vector3f(DEFAULT_SCALE);
    private Vector3f translation = new Vector3f(DEFAULT_TRANSLATION);
    private @Nullable Brightness brightness;
    private float shadowRadius = DEFAULT_SHADOW_RADIUS;
    private float shadowStrength = DEFAULT_SHADOW_STRENGTH;
    private int interpolationDuration = DEFAULT_INTERPOLATION_DURATION;

    public DisplayHologramData(@NotNull String name, @NotNull HologramType type, @NotNull HologramLocation location) {
        super(name, type, location);
    }

    public @NotNull Display.BillboardConstraints getBillboard() {
        return billboard;
    }

    public DisplayHologramData setBillboard(@NotNull Display.BillboardConstraints billboard) {
        if (!Objects.equals(this.billboard, billboard)) {
            this.billboard = billboard;
            setHasChanges(true);
        }
        return this;
    }

    public @NotNull Vector3f getScale() {
        return new Vector3f(scale);
    }

    public DisplayHologramData setScale(@NotNull Vector3f scale) {
        if (!Objects.equals(this.scale, scale)) {
            this.scale = new Vector3f(scale);
            setHasChanges(true);
        }
        return this;
    }

    public @NotNull Vector3f getTranslation() {
        return new Vector3f(translation);
    }

    public DisplayHologramData setTranslation(@NotNull Vector3f translation) {
        if (!Objects.equals(this.translation, translation)) {
            this.translation = new Vector3f(translation);
            setHasChanges(true);
        }
        return this;
    }

    public @Nullable Brightness getBrightness() {
        return brightness;
    }

    public DisplayHologramData setBrightness(@Nullable Brightness brightness) {
        if (!Objects.equals(this.brightness, brightness)) {
            this.brightness = brightness;
            setHasChanges(true);
        }
        return this;
    }

    public float getShadowRadius() {
        return shadowRadius;
    }

    public DisplayHologramData setShadowRadius(float shadowRadius) {
        if (Float.compare(this.shadowRadius, shadowRadius) != 0) {
            this.shadowRadius = shadowRadius;
            setHasChanges(true);
        }
        return this;
    }

    public float getShadowStrength() {
        return shadowStrength;
    }

    public DisplayHologramData setShadowStrength(float shadowStrength) {
        if (Float.compare(this.shadowStrength, shadowStrength) != 0) {
            this.shadowStrength = shadowStrength;
            setHasChanges(true);
        }
        return this;
    }

    public int getInterpolationDuration() {
        return interpolationDuration;
    }

    public DisplayHologramData setInterpolationDuration(int interpolationDuration) {
        if (this.interpolationDuration != interpolationDuration) {
            this.interpolationDuration = interpolationDuration;
            setHasChanges(true);
        }
        return this;
    }

    @Override
    public boolean read(YamlSection section, String name) {
        if (!super.read(section, name)) {
            return false;
        }
        scale = new Vector3f(
                (float) section.getDouble("scale_x", DEFAULT_SCALE.x),
                (float) section.getDouble("scale_y", DEFAULT_SCALE.y),
                (float) section.getDouble("scale_z", DEFAULT_SCALE.z)
        );

        translation = new Vector3f(
                (float) section.getDouble("translation_x", DEFAULT_TRANSLATION.x),
                (float) section.getDouble("translation_y", DEFAULT_TRANSLATION.y),
                (float) section.getDouble("translation_z", DEFAULT_TRANSLATION.z)
        );

        shadowRadius = (float) section.getDouble("shadow_radius", DEFAULT_SHADOW_RADIUS);
        shadowStrength = (float) section.getDouble("shadow_strength", DEFAULT_SHADOW_STRENGTH);
        interpolationDuration = section.getInt("interpolation_duration", DEFAULT_INTERPOLATION_DURATION);

        String billboardStr = section.getString("billboard", DEFAULT_BILLBOARD.name());
        billboard = switch (billboardStr.toLowerCase(Locale.ROOT)) {
            case "fixed" -> Display.BillboardConstraints.FIXED;
            case "vertical" -> Display.BillboardConstraints.VERTICAL;
            case "horizontal" -> Display.BillboardConstraints.HORIZONTAL;
            default -> Display.BillboardConstraints.CENTER;
        };

        int blockBrightness = Math.min(15, section.getInt("block_brightness", -1));
        int skyBrightness = Math.min(15, section.getInt("sky_brightness", -1));
        if (blockBrightness > -1 || skyBrightness > -1) {
            brightness = new Brightness(Math.max(0, blockBrightness), Math.max(0, skyBrightness));
        } else {
            brightness = null;
        }
        return true;
    }

    @Override
    public boolean write(YamlSection section, String name) {
        super.write(section, name);
        section.set("scale_x", (double) scale.x);
        section.set("scale_y", (double) scale.y);
        section.set("scale_z", (double) scale.z);
        section.set("translation_x", (double) translation.x);
        section.set("translation_y", (double) translation.y);
        section.set("translation_z", (double) translation.z);
        section.set("shadow_radius", (double) shadowRadius);
        section.set("shadow_strength", (double) shadowStrength);
        if (interpolationDuration != DEFAULT_INTERPOLATION_DURATION) {
            section.set("interpolation_duration", interpolationDuration);
        }

        if (brightness != null) {
            section.set("block_brightness", brightness.block());
            section.set("sky_brightness", brightness.sky());
        } else {
            section.set("block_brightness", null);
            section.set("sky_brightness", null);
        }

        section.set("billboard", billboard != Display.BillboardConstraints.CENTER
                ? billboard.name().toLowerCase(Locale.ROOT)
                : null);
        return true;
    }

    @Override
    public DisplayHologramData copy(@NotNull String name) {
        DisplayHologramData copy = new DisplayHologramData(name, getType(), getLocation());
        copyCommonDisplayFieldsTo(copy);
        return copy;
    }

    protected void copyCommonDisplayFieldsTo(@NotNull DisplayHologramData target) {
        target.setScale(this.getScale())
                .setShadowRadius(this.getShadowRadius())
                .setShadowStrength(this.getShadowStrength())
                .setBillboard(this.getBillboard())
                .setTranslation(this.getTranslation())
                .setBrightness(this.getBrightness())
                .setInterpolationDuration(this.getInterpolationDuration())
                .setVisibilityDistance(this.getRawVisibilityDistance())
                .setVisibility(this.getVisibility())
                .setPersistent(this.isPersistent())
                .setLinkedNpcName(this.getLinkedNpcName());
    }
}
