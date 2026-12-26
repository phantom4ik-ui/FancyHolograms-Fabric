package de.oliver.fancyholograms.storage.converter;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class ConverterTarget {

    private final @Nullable Pattern pattern;
    private final boolean wildcard;

    private ConverterTarget(@Nullable Pattern pattern, boolean wildcard) {
        this.pattern = pattern;
        this.wildcard = wildcard;
    }

    public static @Nullable ConverterTarget ofStringNullable(@Nullable String input) {
        if (input == null || input.isBlank()) {
            return null;
        }
        if (input.equals("*")) {
            return new ConverterTarget(null, true);
        }
        try {
            return new ConverterTarget(Pattern.compile(input, Pattern.CASE_INSENSITIVE), false);
        } catch (PatternSyntaxException ignored) {
            return null;
        }
    }

    public boolean matches(@NotNull String id) {
        if (wildcard) {
            return true;
        }
        return pattern != null && pattern.matcher(id).matches();
    }
}
