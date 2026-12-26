package de.oliver.fancyholograms.text;

import de.oliver.fancyholograms.api.data.HologramColor;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.net.URI;
import java.util.*;

/**
 * Full-featured Minecraft 26.3 text parser supporting:
 * <ul>
 *     <li>MiniMessage tags: named colors ({@code <red>}, {@code <gold>}, ...), hex ({@code <#RRGGBB>}, {@code <color:#RRGGBB>}),
 *     decorations ({@code <b>}/{@code <bold>}, {@code <i>}/{@code <italic>}, {@code <u>}/{@code <underlined>},
 *     {@code <st>}/{@code <strikethrough>}, {@code <obf>}/{@code <obfuscated>}, {@code <reset>}/{@code <r>}),
 *     closing tags ({@code </red>}, {@code </b>}, etc.)</li>
 *     <li>Multi-stop gradients ({@code <gradient:#ff0000:#00ff00>text</gradient>}) and rainbows ({@code <rainbow>text</rainbow>})</li>
 *     <li>Interactive click & hover tags ({@code <click:run_command:'...'>}, {@code <click:open_url:'...'>},
 *     {@code <click:suggest_command:'...'>}, {@code <click:copy_to_clipboard:'...'>}, {@code <hover:show_text:'...'>})</li>
 *     <li>Legacy ampersand & section color codes ({@code &a}, {@code &l}, {@code §c}, {@code &#RRGGBB}, {@code &x&R&R&G&G&B&B})</li>
 *     <li>Newlines ({@code \n} and {@code <newline>}/{@code <br>})</li>
 * </ul>
 */
public final class TextFormatter {

    private TextFormatter() {
    }

    public static @NotNull MutableComponent parse(@Nullable String input) {
        if (input == null || input.isEmpty()) {
            return Component.empty();
        }

        // Normalize escaped \n if present from chat input, and <br>/<newline>
        String text = input
                .replace("<br>", "\n")
                .replace("<newline>", "\n");

        MutableComponent root = Component.empty();
        Deque<Style> styleStack = new ArrayDeque<>();
        Style currentStyle = Style.EMPTY;

        // Active gradient/rainbow context
        GradientState activeGradient = null;

        StringBuilder buffer = new StringBuilder();
        int len = text.length();
        int i = 0;

        while (i < len) {
            char c = text.charAt(i);

            // Handle legacy &x&R&R&G&G&B&B, &#RRGGBB, and &code / §code
            if ((c == '&' || c == '§') && i + 1 < len) {
                // &#RRGGBB
                if (c == '&' && text.charAt(i + 1) == '#' && i + 7 < len) {
                    String hex = text.substring(i + 2, i + 8);
                    Integer rgb = parseHexRgb(hex);
                    if (rgb != null) {
                        flushBuffer(root, buffer, currentStyle, activeGradient);
                        currentStyle = currentStyle.withColor(TextColor.fromRgb(rgb));
                        i += 8;
                        continue;
                    }
                }
                // &x&R&R&G&G&B&B (BungeeCord legacy hex)
                if ((text.charAt(i + 1) == 'x' || text.charAt(i + 1) == 'X') && i + 13 < len) {
                    StringBuilder hexBuilder = new StringBuilder(6);
                    boolean valid = true;
                    for (int k = 0; k < 6; k++) {
                        char sep = text.charAt(i + 2 + k * 2);
                        char dig = text.charAt(i + 3 + k * 2);
                        if (sep != '&' && sep != '§') {
                            valid = false;
                            break;
                        }
                        hexBuilder.append(dig);
                    }
                    if (valid) {
                        Integer rgb = parseHexRgb(hexBuilder.toString());
                        if (rgb != null) {
                            flushBuffer(root, buffer, currentStyle, activeGradient);
                            currentStyle = currentStyle.withColor(TextColor.fromRgb(rgb));
                            i += 14;
                            continue;
                        }
                    }
                }

                ChatFormatting legacy = ChatFormatting.getByCode(text.charAt(i + 1));
                if (legacy != null) {
                    flushBuffer(root, buffer, currentStyle, activeGradient);
                    if (legacy == ChatFormatting.RESET) {
                        currentStyle = Style.EMPTY;
                        styleStack.clear();
                        activeGradient = null;
                    } else if (legacy.ordinal() < 16) {
                        currentStyle = Style.EMPTY
                                .withClickEvent(currentStyle.getClickEvent())
                                .withHoverEvent(currentStyle.getHoverEvent())
                                .withColor(legacy);
                    } else {
                        currentStyle = currentStyle.applyFormat(legacy);
                    }
                    i += 2;
                    continue;
                }
            }

            // Handle MiniMessage tags <...>
            if (c == '<') {
                int closeIdx = findTagEnd(text, i);
                if (closeIdx > i + 1) {
                    String tagBody = text.substring(i + 1, closeIdx);
                    TagParseResult result = tryHandleTag(tagBody, text, closeIdx + 1, currentStyle, styleStack, activeGradient);
                    if (result != null) {
                        flushBuffer(root, buffer, currentStyle, activeGradient);
                        currentStyle = result.newStyle;
                        activeGradient = result.newGradient;
                        i = closeIdx + 1;
                        continue;
                    }
                }
            }

            buffer.append(c);
            i++;
        }

        flushBuffer(root, buffer, currentStyle, activeGradient);
        return root;
    }

    private static void flushBuffer(
            @NotNull MutableComponent root,
            @NotNull StringBuilder buffer,
            @NotNull Style style,
            @Nullable GradientState gradient
    ) {
        if (buffer.isEmpty()) {
            return;
        }
        String chunk = buffer.toString();
        buffer.setLength(0);

        if (gradient == null) {
            root.append(Component.literal(chunk).setStyle(style));
            return;
        }

        for (int idx = 0; idx < chunk.length(); idx++) {
            char ch = chunk.charAt(idx);
            if (ch == '\n') {
                root.append(Component.literal("\n").setStyle(style));
                continue;
            }
            int rgb = gradient.nextColor();
            root.append(Component.literal(String.valueOf(ch)).setStyle(style.withColor(TextColor.fromRgb(rgb))));
        }
    }

    private static int findTagEnd(@NotNull String text, int start) {
        boolean inSingle = false;
        boolean inDouble = false;
        int depth = 0;
        for (int i = start + 1; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '\'' && !inDouble) {
                inSingle = !inSingle;
            } else if (ch == '"' && !inSingle) {
                inDouble = !inDouble;
            } else if (!inSingle && !inDouble) {
                if (ch == '<') {
                    depth++;
                } else if (ch == '>') {
                    if (depth == 0) {
                        return i;
                    }
                    depth--;
                }
            }
        }
        return -1;
    }

    private record TagParseResult(Style newStyle, @Nullable GradientState newGradient) {
    }

    private static @Nullable TagParseResult tryHandleTag(
            @NotNull String rawTag,
            @NotNull String fullText,
            int contentStartIdx,
            @NotNull Style current,
            @NotNull Deque<Style> stack,
            @Nullable GradientState currentGradient
    ) {
        String trimmed = rawTag.trim();
        if (trimmed.isEmpty()) {
            return null;
        }

        // Closing tag: </...>
        if (trimmed.startsWith("/")) {
            String closeName = trimmed.substring(1).toLowerCase(Locale.ROOT);
            if (closeName.equals("gradient") || closeName.equals("rainbow")) {
                Style restored = stack.isEmpty() ? current : stack.pop();
                return new TagParseResult(restored, null);
            }
            if (!stack.isEmpty()) {
                return new TagParseResult(stack.pop(), currentGradient);
            }
            return new TagParseResult(Style.EMPTY, currentGradient);
        }

        String lower = trimmed.toLowerCase(Locale.ROOT);

        // Reset
        if (lower.equals("reset") || lower.equals("r")) {
            stack.clear();
            return new TagParseResult(Style.EMPTY, null);
        }

        // Decorations
        switch (lower) {
            case "b", "bold" -> {
                stack.push(current);
                return new TagParseResult(current.withBold(true), currentGradient);
            }
            case "!b", "!bold" -> {
                stack.push(current);
                return new TagParseResult(current.withBold(false), currentGradient);
            }
            case "i", "italic", "em" -> {
                stack.push(current);
                return new TagParseResult(current.withItalic(true), currentGradient);
            }
            case "!i", "!italic", "!em" -> {
                stack.push(current);
                return new TagParseResult(current.withItalic(false), currentGradient);
            }
            case "u", "underlined" -> {
                stack.push(current);
                return new TagParseResult(current.withUnderlined(true), currentGradient);
            }
            case "!u", "!underlined" -> {
                stack.push(current);
                return new TagParseResult(current.withUnderlined(false), currentGradient);
            }
            case "st", "strikethrough" -> {
                stack.push(current);
                return new TagParseResult(current.withStrikethrough(true), currentGradient);
            }
            case "!st", "!strikethrough" -> {
                stack.push(current);
                return new TagParseResult(current.withStrikethrough(false), currentGradient);
            }
            case "obf", "obfuscated" -> {
                stack.push(current);
                return new TagParseResult(current.withObfuscated(true), currentGradient);
            }
            case "!obf", "!obfuscated" -> {
                stack.push(current);
                return new TagParseResult(current.withObfuscated(false), currentGradient);
            }
        }

        // Direct hex tag <#RRGGBB>
        if (lower.startsWith("#") && lower.length() == 7) {
            Integer rgb = parseHexRgb(lower.substring(1));
            if (rgb != null) {
                stack.push(current);
                return new TagParseResult(current.withColor(TextColor.fromRgb(rgb)), null);
            }
        }

        // <color:...> or <c:...>
        if (lower.startsWith("color:") || lower.startsWith("c:") || lower.startsWith("colour:")) {
            String value = trimmed.substring(trimmed.indexOf(':') + 1).trim();
            Integer rgb = resolveColorRgb(value);
            if (rgb != null) {
                stack.push(current);
                return new TagParseResult(current.withColor(TextColor.fromRgb(rgb)), null);
            }
        }

        // Named color <red>, <gold>, <dark_aqua>, etc.
        Integer namedRgb = HologramColor.getNamedColorRGB(lower);
        if (namedRgb != null) {
            stack.push(current);
            return new TagParseResult(current.withColor(TextColor.fromRgb(namedRgb)), null);
        }

        // <gradient:#c1:#c2[:#c3...]>
        if (lower.startsWith("gradient")) {
            List<Integer> stops = new ArrayList<>();
            if (lower.startsWith("gradient:")) {
                String[] parts = trimmed.substring("gradient:".length()).split(":");
                for (String part : parts) {
                    Integer rgb = resolveColorRgb(part);
                    if (rgb != null) {
                        stops.add(rgb);
                    }
                }
            }
            if (stops.size() < 2) {
                stops = List.of(0xFFFFFF, 0x000000);
            }
            int spanLen = estimateVisibleLengthUntilClose(fullText, contentStartIdx, "</gradient>");
            stack.push(current);
            return new TagParseResult(current, GradientState.gradient(stops, Math.max(1, spanLen)));
        }

        // <rainbow[:phase]>
        if (lower.equals("rainbow") || lower.startsWith("rainbow:")) {
            int spanLen = estimateVisibleLengthUntilClose(fullText, contentStartIdx, "</rainbow>");
            stack.push(current);
            return new TagParseResult(current, GradientState.rainbow(Math.max(1, spanLen)));
        }

        // <click:action:'value'>
        if (lower.startsWith("click:")) {
            String rest = trimmed.substring("click:".length());
            int colon = rest.indexOf(':');
            if (colon > 0) {
                String action = rest.substring(0, colon).toLowerCase(Locale.ROOT).trim();
                String value = stripQuotes(rest.substring(colon + 1).trim());
                ClickEvent clickEvent = createClickEvent(action, value);
                if (clickEvent != null) {
                    stack.push(current);
                    return new TagParseResult(current.withClickEvent(clickEvent), currentGradient);
                }
            }
        }

        // <hover:show_text:'...'>
        if (lower.startsWith("hover:show_text:")) {
            String value = stripQuotes(trimmed.substring("hover:show_text:".length()).trim());
            Component hoverComp = parse(value);
            stack.push(current);
            return new TagParseResult(current.withHoverEvent(new HoverEvent.ShowText(hoverComp)), currentGradient);
        }

        return null;
    }

    private static @Nullable ClickEvent createClickEvent(@NotNull String action, @NotNull String value) {
        return switch (action) {
            case "run_command" -> new ClickEvent.RunCommand(value);
            case "suggest_command" -> new ClickEvent.SuggestCommand(value);
            case "copy_to_clipboard" -> new ClickEvent.CopyToClipboard(value);
            case "open_url" -> {
                try {
                    yield new ClickEvent.OpenUrl(URI.create(value));
                } catch (Exception ignored) {
                    yield null;
                }
            }
            default -> null;
        };
    }

    private static @NotNull String stripQuotes(@NotNull String s) {
        if (s.length() >= 2) {
            char first = s.charAt(0);
            char last = s.charAt(s.length() - 1);
            if ((first == '\'' && last == '\'') || (first == '"' && last == '"')) {
                return s.substring(1, s.length() - 1);
            }
        }
        return s;
    }

    private static @Nullable Integer resolveColorRgb(@NotNull String raw) {
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.startsWith("#") && s.length() == 7) {
            return parseHexRgb(s.substring(1));
        }
        return HologramColor.getNamedColorRGB(s);
    }

    private static @Nullable Integer parseHexRgb(@NotNull String hex6) {
        if (hex6.length() != 6) {
            return null;
        }
        try {
            return Integer.parseInt(hex6, 16) & 0xFFFFFF;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static int estimateVisibleLengthUntilClose(@NotNull String text, int startIdx, @NotNull String closeTag) {
        int end = text.toLowerCase(Locale.ROOT).indexOf(closeTag, startIdx);
        if (end < 0) {
            end = text.length();
        }
        int visible = 0;
        boolean inTag = false;
        for (int i = startIdx; i < end; i++) {
            char c = text.charAt(i);
            if (c == '<') {
                inTag = true;
            } else if (c == '>') {
                inTag = false;
            } else if (!inTag && c != '\n') {
                if ((c == '&' || c == '§') && i + 1 < end) {
                    i++;
                } else {
                    visible++;
                }
            }
        }
        return Math.max(1, visible);
    }

    private static final class GradientState {
        private final @Nullable List<Integer> stops;
        private final boolean rainbow;
        private final int totalLength;
        private int index = 0;

        private GradientState(@Nullable List<Integer> stops, boolean rainbow, int totalLength) {
            this.stops = stops;
            this.rainbow = rainbow;
            this.totalLength = Math.max(1, totalLength);
        }

        static GradientState gradient(List<Integer> stops, int totalLength) {
            return new GradientState(stops, false, totalLength);
        }

        static GradientState rainbow(int totalLength) {
            return new GradientState(null, true, totalLength);
        }

        int nextColor() {
            float progress = totalLength <= 1 ? 0f : Math.min(1f, (float) index / (float) (totalLength - 1));
            index++;
            if (rainbow) {
                return hsvToRgb(progress, 0.9f, 1.0f);
            }
            assert stops != null;
            int segments = stops.size() - 1;
            float scaled = progress * segments;
            int seg = Math.min(segments - 1, (int) scaled);
            float localT = scaled - seg;
            return lerpRgb(stops.get(seg), stops.get(seg + 1), localT);
        }

        private static int lerpRgb(int c1, int c2, float t) {
            int r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
            int r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
            int r = Math.round(r1 + (r2 - r1) * t);
            int g = Math.round(g1 + (g2 - g1) * t);
            int b = Math.round(b1 + (b2 - b1) * t);
            return (r << 16) | (g << 8) | b;
        }

        private static int hsvToRgb(float h, float s, float v) {
            float hh = (h % 1.0f) * 6.0f;
            int sector = (int) Math.floor(hh);
            float f = hh - sector;
            float p = v * (1 - s);
            float q = v * (1 - s * f);
            float t = v * (1 - s * (1 - f));
            float r, g, b;
            switch (sector % 6) {
                case 0 -> { r = v; g = t; b = p; }
                case 1 -> { r = q; g = v; b = p; }
                case 2 -> { r = p; g = v; b = t; }
                case 3 -> { r = p; g = q; b = v; }
                case 4 -> { r = t; g = p; b = v; }
                default -> { r = v; g = p; b = q; }
            }
            return ((Math.round(r * 255) & 0xFF) << 16)
                    | ((Math.round(g * 255) & 0xFF) << 8)
                    | (Math.round(b * 255) & 0xFF);
        }
    }
}
