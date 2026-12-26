package de.oliver.fancyholograms.api.data;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * ARGB color representation matching Paper/Bukkit's Color semantics for FancyHolograms backgrounds.
 */
public final class HologramColor {

    public static final HologramColor TRANSPARENT = new HologramColor(0x00000000);

    private static final Map<String, Integer> NAMED_COLORS = new LinkedHashMap<>();

    static {
        NAMED_COLORS.put("black", 0x000000);
        NAMED_COLORS.put("dark_blue", 0x0000AA);
        NAMED_COLORS.put("dark_green", 0x00AA00);
        NAMED_COLORS.put("dark_aqua", 0x00AAAA);
        NAMED_COLORS.put("dark_red", 0xAA0000);
        NAMED_COLORS.put("dark_purple", 0xAA00AA);
        NAMED_COLORS.put("gold", 0xFFAA00);
        NAMED_COLORS.put("gray", 0xAAAAAA);
        NAMED_COLORS.put("dark_gray", 0x555555);
        NAMED_COLORS.put("blue", 0x5555FF);
        NAMED_COLORS.put("green", 0x55FF55);
        NAMED_COLORS.put("aqua", 0x55FFFF);
        NAMED_COLORS.put("red", 0xFF5555);
        NAMED_COLORS.put("light_purple", 0xFF55FF);
        NAMED_COLORS.put("yellow", 0xFFFF55);
        NAMED_COLORS.put("white", 0xFFFFFF);
    }

    private final int argb;

    private HologramColor(int argb) {
        this.argb = argb;
    }

    public static @NotNull HologramColor fromARGB(int argb) {
        if (argb == 0) {
            return TRANSPARENT;
        }
        return new HologramColor(argb);
    }

    public static @NotNull HologramColor fromARGB(int alpha, int red, int green, int blue) {
        int val = ((alpha & 0xFF) << 24) | ((red & 0xFF) << 16) | ((green & 0xFF) << 8) | (blue & 0xFF);
        return fromARGB(val);
    }

    public static @NotNull HologramColor fromRGB(int rgb) {
        return fromARGB(0xFF000000 | (rgb & 0x00FFFFFF));
    }

    public int asARGB() {
        return argb;
    }

    public int asRGB() {
        return argb & 0x00FFFFFF;
    }

    public int getAlpha() {
        return (argb >>> 24) & 0xFF;
    }

    public int getRed() {
        return (argb >>> 16) & 0xFF;
    }

    public int getGreen() {
        return (argb >>> 8) & 0xFF;
    }

    public int getBlue() {
        return argb & 0xFF;
    }

    public @NotNull HologramColor setAlpha(int alpha) {
        return fromARGB(((alpha & 0xFF) << 24) | (this.argb & 0x00FFFFFF));
    }

    public static @NotNull Set<String> getNamedColorKeys() {
        return NAMED_COLORS.keySet();
    }

    public static @Nullable Integer getNamedColorRGB(@NotNull String name) {
        return NAMED_COLORS.get(name.toLowerCase(Locale.ROOT).trim().replace(' ', '_'));
    }

    public static @Nullable String getNameForRGB(int rgb) {
        int masked = rgb & 0x00FFFFFF;
        for (Map.Entry<String, Integer> entry : NAMED_COLORS.entrySet()) {
            if (entry.getValue() == masked) {
                return entry.getKey();
            }
        }
        return null;
    }

    /**
     * Parses a background color string in FancyHolograms format:
     * "transparent", "#RRGGBB", "#AARRGGBB", or a named Minecraft color.
     */
    public static @Nullable HologramColor parse(@NotNull String input) {
        String color = input.toLowerCase(Locale.ROOT).trim();
        if (color.equals("transparent")) {
            return TRANSPARENT;
        }
        if (color.startsWith("#")) {
            try {
                String hex = color.substring(1);
                if (hex.length() != 6 && hex.length() != 8) {
                    return null;
                }
                int parsed = (int) Long.parseLong(hex, 16);
                HologramColor result = fromARGB(parsed);
                if (hex.length() == 6) {
                    result = result.setAlpha(255);
                }
                return result;
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        Integer named = getNamedColorRGB(color);
        if (named != null) {
            return fromARGB(named | 0xC8000000);
        }
        return null;
    }

    public @NotNull String toConfigString() {
        if (this.argb == 0) {
            return "transparent";
        }
        if (getAlpha() == 255) {
            String named = getNameForRGB(asRGB());
            if (named != null) {
                return named;
            }
        }
        return "#" + String.format("%08x", argb);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof HologramColor that)) return false;
        return argb == that.argb;
    }

    @Override
    public int hashCode() {
        return Objects.hash(argb);
    }

    @Override
    public String toString() {
        return toConfigString();
    }
}
