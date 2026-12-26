package de.oliver.fancyholograms.text;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

/**
 * Styled feedback messages matching FancyLib's MessageHelper look and feel.
 */
public final class MessageHelper {

    public static final String PRIMARY_COLOR = "#3498db";
    public static final String SUCCESS_COLOR = "#2ecc71";
    public static final String WARNING_COLOR = "#f39c12";
    public static final String ERROR_COLOR = "#e74c3c";

    private MessageHelper() {
    }

    public static void info(@NotNull CommandSourceStack source, @NotNull String message) {
        Component comp = TextFormatter.parse("<" + PRIMARY_COLOR + ">" + message);
        source.sendSuccess(() -> comp, false);
    }

    public static void success(@NotNull CommandSourceStack source, @NotNull String message) {
        Component comp = TextFormatter.parse("<" + SUCCESS_COLOR + ">" + message);
        source.sendSuccess(() -> comp, false);
    }

    public static void warning(@NotNull CommandSourceStack source, @NotNull String message) {
        Component comp = TextFormatter.parse("<" + WARNING_COLOR + ">" + message);
        source.sendSuccess(() -> comp, false);
    }

    public static void error(@NotNull CommandSourceStack source, @NotNull String message) {
        Component comp = TextFormatter.parse("<" + ERROR_COLOR + ">" + message);
        source.sendFailure(comp);
    }
}
