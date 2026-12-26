package de.oliver.fancyholograms.api.data;

import de.oliver.fancyholograms.api.hologram.Hologram;
import de.oliver.fancyholograms.api.hologram.HologramType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class TextHologramData extends DisplayHologramData {

    public enum TextAlignment {
        CENTER,
        LEFT,
        RIGHT;

        public static @Nullable TextAlignment byName(@Nullable String name) {
            if (name == null) return null;
            for (TextAlignment value : values()) {
                if (value.name().equalsIgnoreCase(name)) {
                    return value;
                }
            }
            return null;
        }
    }

    public static final TextAlignment DEFAULT_TEXT_ALIGNMENT = TextAlignment.CENTER;
    public static final boolean DEFAULT_TEXT_SHADOW_STATE = false;
    public static final boolean DEFAULT_SEE_THROUGH = false;
    public static final int DEFAULT_TEXT_UPDATE_INTERVAL = -1;

    private List<String> text;
    private @Nullable HologramColor background;
    private TextAlignment textAlignment = DEFAULT_TEXT_ALIGNMENT;
    private boolean textShadow = DEFAULT_TEXT_SHADOW_STATE;
    private boolean seeThrough = DEFAULT_SEE_THROUGH;
    private int textUpdateInterval = DEFAULT_TEXT_UPDATE_INTERVAL;

    public TextHologramData(@NotNull String name, @NotNull HologramLocation location) {
        super(name, HologramType.TEXT, location);
        this.text = new ArrayList<>(List.of("Edit this line with /hologram edit " + name));
    }

    public @NotNull List<String> getText() {
        return text;
    }

    public TextHologramData setText(@NotNull List<String> text) {
        if (!Objects.equals(this.text, text)) {
            this.text = new ArrayList<>(text);
            setHasChanges(true);
        }
        return this;
    }

    public void addLine(@NotNull String line) {
        this.text.add(line);
        setHasChanges(true);
    }

    public void removeLine(int index) {
        this.text.remove(index);
        setHasChanges(true);
    }

    public @Nullable HologramColor getBackground() {
        return background;
    }

    public TextHologramData setBackground(@Nullable HologramColor background) {
        if (!Objects.equals(this.background, background)) {
            this.background = background;
            setHasChanges(true);
        }
        return this;
    }

    public @NotNull TextAlignment getTextAlignment() {
        return textAlignment;
    }

    public TextHologramData setTextAlignment(@NotNull TextAlignment textAlignment) {
        if (!Objects.equals(this.textAlignment, textAlignment)) {
            this.textAlignment = textAlignment;
            setHasChanges(true);
        }
        return this;
    }

    public boolean hasTextShadow() {
        return textShadow;
    }

    public TextHologramData setTextShadow(boolean textShadow) {
        if (this.textShadow != textShadow) {
            this.textShadow = textShadow;
            setHasChanges(true);
        }
        return this;
    }

    public boolean isSeeThrough() {
        return seeThrough;
    }

    public TextHologramData setSeeThrough(boolean seeThrough) {
        if (this.seeThrough != seeThrough) {
            this.seeThrough = seeThrough;
            setHasChanges(true);
        }
        return this;
    }

    public int getTextUpdateInterval() {
        return textUpdateInterval;
    }

    public TextHologramData setTextUpdateInterval(int textUpdateInterval) {
        if (this.textUpdateInterval != textUpdateInterval) {
            this.textUpdateInterval = textUpdateInterval;
            setHasChanges(true);
        }
        return this;
    }

    @Override
    public boolean read(YamlSection section, String name) {
        if (!super.read(section, name)) {
            return false;
        }
        text = section.getStringList("text");
        if (text.isEmpty()) {
            text = new ArrayList<>(List.of("Could not load hologram text"));
        }

        textShadow = section.getBoolean("text_shadow", DEFAULT_TEXT_SHADOW_STATE);
        seeThrough = section.getBoolean("see_through", DEFAULT_SEE_THROUGH);
        textUpdateInterval = section.getInt("update_text_interval", DEFAULT_TEXT_UPDATE_INTERVAL);

        String alignmentStr = section.getString("text_alignment", DEFAULT_TEXT_ALIGNMENT.name().toLowerCase(Locale.ROOT));
        textAlignment = switch (alignmentStr.toLowerCase(Locale.ROOT)) {
            case "right" -> TextAlignment.RIGHT;
            case "left" -> TextAlignment.LEFT;
            default -> TextAlignment.CENTER;
        };

        background = null;
        String backgroundStr = section.getString("background", null);
        if (backgroundStr != null) {
            if (backgroundStr.equalsIgnoreCase("transparent")) {
                background = Hologram.TRANSPARENT;
            } else {
                background = HologramColor.parse(backgroundStr);
            }
        }
        return true;
    }

    @Override
    public boolean write(YamlSection section, String name) {
        super.write(section, name);
        section.set("text", new ArrayList<>(text));
        section.set("text_shadow", textShadow);
        section.set("see_through", seeThrough);
        section.set("text_alignment", textAlignment.name().toLowerCase(Locale.ROOT));
        section.set("update_text_interval", textUpdateInterval);

        String color = background != null ? background.toConfigString() : null;
        section.set("background", color);
        return true;
    }

    @Override
    public TextHologramData copy(@NotNull String name) {
        TextHologramData copy = new TextHologramData(name, getLocation());
        copy.setText(this.getText())
                .setBackground(this.getBackground())
                .setTextAlignment(this.getTextAlignment())
                .setTextShadow(this.hasTextShadow())
                .setSeeThrough(this.isSeeThrough())
                .setTextUpdateInterval(this.getTextUpdateInterval());
        copyCommonDisplayFieldsTo(copy);
        return copy;
    }
}
