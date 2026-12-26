package de.oliver.fancyholograms.storage.converter;

import de.oliver.fancyholograms.api.data.HologramData;
import de.oliver.fancyholograms.text.MessageHelper;
import net.minecraft.commands.CommandSourceStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public final class HologramConversionSession {

    private final @NotNull ConverterTarget target;
    private final @NotNull CommandSourceStack invoker;
    private final @NotNull String[] additionalArguments;

    public HologramConversionSession(
            @NotNull ConverterTarget target,
            @NotNull CommandSourceStack invoker,
            @NotNull String[] additionalArguments
    ) {
        this.target = target;
        this.invoker = invoker;
        this.additionalArguments = additionalArguments;
    }

    public @NotNull ConverterTarget getTarget() {
        return target;
    }

    public @NotNull CommandSourceStack getInvoker() {
        return invoker;
    }

    public @NotNull String[] getAdditionalArguments() {
        return additionalArguments;
    }

    public void logSuccessfulConversion(@NotNull String id, @NotNull List<HologramData> produced) {
        MessageHelper.info(invoker, "Converted '" + id + "' -> " + produced.size() + " hologram(s).");
    }

    public void logUnsuccessfulConversion(@NotNull String id, @NotNull String reason) {
        MessageHelper.warning(invoker, "Skipped '" + id + "': " + reason);
    }
}
