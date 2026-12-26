package de.oliver.fancyholograms.util;

import de.oliver.fancyholograms.text.MessageHelper;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public final class Constants {

    private Constants() {
    }

    public static final String MOD_ID = "fancyholograms";
    public static final String MOD_VERSION = "2.13.0+mc26.3";

    private static final DecimalFormatSymbols US_SYMBOLS = DecimalFormatSymbols.getInstance(Locale.US);

    public static final DecimalFormat DECIMAL_FORMAT = new DecimalFormat("#########.##", US_SYMBOLS);
    public static final DecimalFormat COORDINATES_DECIMAL_FORMAT = new DecimalFormat("#########.##", US_SYMBOLS);

    public static final String FH_COMMAND_USAGE = "/fancyholograms <save|reload|version|convert>";

    public static final String HELP_TEXT = """
            <%primary_color%><b>FancyHolograms commands help:</b><reset>
            <%primary_color%>- /hologram help <dark_gray>- <white>Shows all (sub)commands
            <%primary_color%>- /hologram list [page] <dark_gray>- <white>Shows an overview of all holograms
            <%primary_color%>- /hologram nearby <range> <dark_gray>- <white>Shows all holograms nearby you in a range
            <%primary_color%>- /hologram info <name> <dark_gray>- <white>Shows detailed info about a hologram
            <%primary_color%>- /hologram teleport <name> <dark_gray>- <white>Teleports you to a hologram
            <%primary_color%>- /hologram create <text|item|block> <name> <dark_gray>- <white>Creates a new hologram
            <%primary_color%>- /hologram remove <name> <dark_gray>- <white>Removes a hologram
            <%primary_color%>- /hologram copy <hologram> <new name> <dark_gray>- <white>Copies a hologram
            <%primary_color%>- /hologram edit <hologram> addLine <text ...> <dark_gray>- <white>Adds a line at the bottom
            <%primary_color%>- /hologram edit <hologram> removeLine <line> <dark_gray>- <white>Removes a line
            <%primary_color%>- /hologram edit <hologram> insertBefore <line> <text ...> <dark_gray>- <white>Inserts a line before another
            <%primary_color%>- /hologram edit <hologram> insertAfter <line> <text ...> <dark_gray>- <white>Inserts a line after another
            <%primary_color%>- /hologram edit <hologram> setLine <line> <text ...> <dark_gray>- <white>Edits a line
            <%primary_color%>- /hologram edit <hologram> moveHere / position <dark_gray>- <white>Moves the hologram to you
            <%primary_color%>- /hologram edit <hologram> center <dark_gray>- <white>Centers the hologram on the block
            <%primary_color%>- /hologram edit <hologram> moveTo <x> <y> <z> [yaw] [pitch] <dark_gray>- <white>Moves to coordinates (~ or ~~)
            <%primary_color%>- /hologram edit <hologram> rotate <degrees> <dark_gray>- <white>Rotates yaw of the hologram
            <%primary_color%>- /hologram edit <hologram> rotatepitch <degrees> <dark_gray>- <white>Rotates pitch of the hologram
            <%primary_color%>- /hologram edit <hologram> scale <x> [y] [z] <dark_gray>- <white>Changes the scale of the hologram
            <%primary_color%>- /hologram edit <hologram> translate <x> [y] [z] <dark_gray>- <white>Changes the translation offset
            <%primary_color%>- /hologram edit <hologram> billboard <center|fixed|horizontal|vertical> <dark_gray>- <white>Changes billboard mode
            <%primary_color%>- /hologram edit <hologram> background <color|transparent|reset> <dark_gray>- <white>Changes background color
            <%primary_color%>- /hologram edit <hologram> textShadow <true|false> <dark_gray>- <white>Enables/disables text shadow
            <%primary_color%>- /hologram edit <hologram> textAlignment <center|left|right> <dark_gray>- <white>Sets text alignment
            <%primary_color%>- /hologram edit <hologram> seeThrough <true|false> <dark_gray>- <white>See text through blocks
            <%primary_color%>- /hologram edit <hologram> shadowRadius <value> <dark_gray>- <white>Changes shadow radius
            <%primary_color%>- /hologram edit <hologram> shadowStrength <value> <dark_gray>- <white>Changes shadow strength
            <%primary_color%>- /hologram edit <hologram> brightness <block|sky> <0-15> <dark_gray>- <white>Changes display brightness
            <%primary_color%>- /hologram edit <hologram> visibility <ALL|PERMISSION_REQUIRED|MANUAL> <dark_gray>- <white>Sets visibility mode
            <%primary_color%>- /hologram edit <hologram> visibilityDistance <blocks> <dark_gray>- <white>Sets view distance
            <%primary_color%>- /hologram edit <hologram> updateTextInterval <interval|never> <dark_gray>- <white>Sets text refresh interval
            <%primary_color%>- /hologram edit <hologram> block <block_id> <dark_gray>- <white>Changes block display block
            <%primary_color%>- /hologram edit <hologram> item [item_id] <dark_gray>- <white>Sets item from hand or ID""".replace("%primary_color%", MessageHelper.PRIMARY_COLOR);

    public static final String INVALID_NEARBY_RANGE = "Provide an integer radius to search for holograms nearby.";
}
