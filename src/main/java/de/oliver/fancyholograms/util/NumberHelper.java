package de.oliver.fancyholograms.util;

import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public final class NumberHelper {

    private NumberHelper() {
    }

    public static Optional<Integer> parseInt(@Nullable String input) {
        if (input == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(Integer.parseInt(input.trim()));
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }
    }

    public static Optional<Float> parseFloat(@Nullable String input) {
        if (input == null) {
            return Optional.empty();
        }
        try {
            float val = Float.parseFloat(input.trim());
            return Float.isFinite(val) ? Optional.of(val) : Optional.empty();
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }
    }

    public static Optional<Double> parseDouble(@Nullable String input) {
        if (input == null) {
            return Optional.empty();
        }
        try {
            double val = Double.parseDouble(input.trim());
            return Double.isFinite(val) ? Optional.of(val) : Optional.empty();
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }
    }
}
