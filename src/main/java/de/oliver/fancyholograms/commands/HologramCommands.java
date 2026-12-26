package de.oliver.fancyholograms.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import de.oliver.fancyholograms.FancyHolograms;
import de.oliver.fancyholograms.api.data.*;
import de.oliver.fancyholograms.api.data.property.Visibility;
import de.oliver.fancyholograms.api.events.HologramCreateEvent;
import de.oliver.fancyholograms.api.events.HologramDeleteEvent;
import de.oliver.fancyholograms.api.events.HologramUpdateEvent;
import de.oliver.fancyholograms.api.hologram.Hologram;
import de.oliver.fancyholograms.api.hologram.HologramType;
import de.oliver.fancyholograms.storage.converter.ConverterTarget;
import de.oliver.fancyholograms.storage.converter.FHConversionRegistry;
import de.oliver.fancyholograms.storage.converter.HologramConversionSession;
import de.oliver.fancyholograms.text.MessageHelper;
import de.oliver.fancyholograms.util.Constants;
import de.oliver.fancyholograms.util.NumberHelper;
import de.oliver.fancyholograms.util.PermissionHelper;
import de.oliver.fancyholograms.util.WorldHelper;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.*;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * Registers the complete FancyHolograms 2.13.0 command suite using Brigadier:
 * {@code /hologram} (aliases {@code /holograms}, {@code /holo}, {@code /fholo}) and {@code /fancyholograms}.
 */
public final class HologramCommands {

    private HologramCommands() {
    }

    public static void register(@NotNull FancyHolograms mod, @NotNull CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralCommandNode<CommandSourceStack> mainNode = dispatcher.register(buildHologramCommand(mod, "hologram"));
        // Register aliases matching Paper's /holograms, /holo, /fholo
        dispatcher.register(buildHologramCommand(mod, "holograms"));
        dispatcher.register(buildHologramCommand(mod, "holo"));
        dispatcher.register(buildHologramCommand(mod, "fholo"));

        dispatcher.register(buildFancyHologramsCommand(mod));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildFancyHologramsCommand(@NotNull FancyHolograms mod) {
        SuggestionProvider<CommandSourceStack> converterSuggestions = (ctx, builder) ->
                SharedSuggestionProvider.suggest(FHConversionRegistry.getAllConverterIds(), builder);

        SuggestionProvider<CommandSourceStack> targetSuggestions = (ctx, builder) -> {
            String convId = StringArgumentType.getString(ctx, "converter");
            List<String> list = new ArrayList<>();
            list.add("*");
            FHConversionRegistry.getConverterById(convId)
                    .ifPresent(conv -> list.addAll(conv.getConvertableHolograms()));
            return SharedSuggestionProvider.suggest(list, builder);
        };

        return Commands.literal("fancyholograms")
                .requires(PermissionHelper::isAdmin)
                .executes(ctx -> {
                    MessageHelper.info(ctx.getSource(), Constants.FH_COMMAND_USAGE);
                    return 1;
                })
                .then(Commands.literal("save").executes(ctx -> {
                    mod.getHologramsManager().saveHolograms();
                    MessageHelper.success(ctx.getSource(), "Saved all holograms");
                    return 1;
                }))
                .then(Commands.literal("reload").executes(ctx -> {
                    mod.getHologramConfiguration().reload(mod);
                    mod.getHologramsManager().reloadHolograms();
                    MessageHelper.success(ctx.getSource(), "Reloaded config and holograms");
                    return 1;
                }))
                .then(Commands.literal("version").executes(ctx -> {
                    int count = mod.getHologramsManager().getHolograms().size();
                    MessageHelper.info(ctx.getSource(),
                            "<b>FancyHolograms</b> <gray>v" + Constants.MOD_VERSION
                                    + " <dark_gray>| <gray>Fabric 26.3 <dark_gray>| <gray>" + count + " hologram(s) loaded");
                    return 1;
                }))
                .then(Commands.literal("convert")
                        .then(Commands.argument("converter", StringArgumentType.word())
                                .suggests(converterSuggestions)
                                .then(Commands.argument("targetAndArgs", StringArgumentType.greedyString())
                                        .suggests(targetSuggestions)
                                        .executes(ctx -> {
                                            String[] parts = StringArgumentType.getString(ctx, "targetAndArgs").trim().split("\\s+");
                                            String targetStr = parts[0];
                                            String[] extra = parts.length > 1 ? Arrays.copyOfRange(parts, 1, parts.length) : new String[0];
                                            return runConvert(mod, ctx, targetStr, extra);
                                        }))))
                ;
    }

    private static int runConvert(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, @NotNull String targetStr, @NotNull String[] extra) {
        CommandSourceStack source = ctx.getSource();
        String converterId = StringArgumentType.getString(ctx, "converter");

        var optConverter = FHConversionRegistry.getConverterById(converterId);
        if (optConverter.isEmpty()) {
            MessageHelper.error(source, "That converter is not registered.");
            return 0;
        }

        ConverterTarget target = ConverterTarget.ofStringNullable(targetStr);
        if (target == null) {
            MessageHelper.error(source, "Invalid regex for your conversion target!");
            return 0;
        }

        String[] allArgs = new String[extra.length + 1];
        allArgs[0] = targetStr;
        System.arraycopy(extra, 0, allArgs, 1, extra.length);

        HologramConversionSession session = new HologramConversionSession(target, source, allArgs);
        try {
            List<HologramData> holograms = optConverter.get().convert(session);
            for (HologramData data : holograms) {
                Hologram hologram = mod.getHologramsManager().create(data);
                mod.getHologramsManager().addHologram(hologram);
                if (mod.getServer() != null) {
                    for (ServerPlayer p : mod.getServer().getPlayerList().getPlayers()) {
                        hologram.forceUpdateShownStateFor(p);
                    }
                }
            }
            mod.getHologramsManager().saveHolograms();
            MessageHelper.success(source, "Converted successfully, produced " + holograms.size() + " total holograms!");
            return 1;
        } catch (Exception e) {
            MessageHelper.error(source, e.getMessage() != null ? e.getMessage() : "Conversion failed");
            return 0;
        }
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildHologramCommand(@NotNull FancyHolograms mod, @NotNull String literal) {
        SuggestionProvider<CommandSourceStack> holoNameSuggestions = (ctx, builder) ->
                SharedSuggestionProvider.suggest(
                        mod.getHologramsManager().getPersistentHolograms().stream()
                                .map(h -> h.getData().getName()),
                        builder
                );

        SuggestionProvider<CommandSourceStack> typeSuggestions = (ctx, builder) ->
                SharedSuggestionProvider.suggest(List.of("text", "item", "block"), builder);

        SuggestionProvider<CommandSourceStack> billboardSuggestions = (ctx, builder) ->
                SharedSuggestionProvider.suggest(List.of("fixed", "vertical", "horizontal", "center"), builder);

        SuggestionProvider<CommandSourceStack> alignmentSuggestions = (ctx, builder) ->
                SharedSuggestionProvider.suggest(List.of("center", "left", "right"), builder);

        SuggestionProvider<CommandSourceStack> boolSuggestions = (ctx, builder) ->
                SharedSuggestionProvider.suggest(List.of("true", "false"), builder);

        SuggestionProvider<CommandSourceStack> visibilitySuggestions = (ctx, builder) ->
                SharedSuggestionProvider.suggest(
                        Arrays.stream(Visibility.values()).map(Enum::name),
                        builder
                );

        SuggestionProvider<CommandSourceStack> brightnessTypeSuggestions = (ctx, builder) ->
                SharedSuggestionProvider.suggest(List.of("block", "sky"), builder);

        SuggestionProvider<CommandSourceStack> brightnessValueSuggestions = (ctx, builder) ->
                SharedSuggestionProvider.suggest(List.of("0", "5", "10", "15"), builder);

        SuggestionProvider<CommandSourceStack> backgroundSuggestions = (ctx, builder) -> {
            List<String> colors = new ArrayList<>(HologramColor.getNamedColorKeys());
            colors.add("reset");
            colors.add("default");
            colors.add("transparent");
            return SharedSuggestionProvider.suggest(colors, builder);
        };

        SuggestionProvider<CommandSourceStack> lineIndexSuggestions = (ctx, builder) -> {
            String holoName = StringArgumentType.getString(ctx, "hologram");
            var opt = mod.getHologramsManager().getHologram(holoName);
            if (opt.isPresent() && opt.get().getData() instanceof TextHologramData textData) {
                return SharedSuggestionProvider.suggest(
                        IntStream.rangeClosed(1, Math.max(1, textData.getText().size()))
                                .mapToObj(Integer::toString),
                        builder
                );
            }
            return builder.buildFuture();
        };

        SuggestionProvider<CommandSourceStack> existingLineTextSuggestions = (ctx, builder) -> {
            String holoName = StringArgumentType.getString(ctx, "hologram");
            int lineNum = IntegerArgumentType.getInteger(ctx, "line");
            var opt = mod.getHologramsManager().getHologram(holoName);
            if (opt.isPresent() && opt.get().getData() instanceof TextHologramData textData) {
                if (lineNum >= 1 && lineNum <= textData.getText().size()) {
                    builder.suggest(textData.getText().get(lineNum - 1));
                }
            }
            return builder.buildFuture();
        };

        SuggestionProvider<CommandSourceStack> coordSuggestions = (ctx, builder) ->
                SharedSuggestionProvider.suggest(List.of("~", "~~"), builder);

        SuggestionProvider<CommandSourceStack> blockSuggestions = (ctx, builder) ->
                SharedSuggestionProvider.suggest(
                        BuiltInRegistries.BLOCK.keySet().stream().map(id ->
                                id.getNamespace().equals("minecraft") ? id.getPath() : id.toString()),
                        builder
                );

        SuggestionProvider<CommandSourceStack> itemSuggestions = (ctx, builder) ->
                SharedSuggestionProvider.suggest(
                        BuiltInRegistries.ITEM.keySet().stream().map(id ->
                                id.getNamespace().equals("minecraft") ? id.getPath() : id.toString()),
                        builder
                );

        SuggestionProvider<CommandSourceStack> intervalSuggestions = (ctx, builder) ->
                SharedSuggestionProvider.suggest(List.of("never", "off", "none", "500", "1s", "5s", "1m"), builder);

        return Commands.literal(literal)
                .requires(PermissionHelper::isAdmin)
                .executes(ctx -> {
                    MessageHelper.info(ctx.getSource(), Constants.HELP_TEXT);
                    return 1;
                })

                // /hologram help
                .then(Commands.literal("help").executes(ctx -> {
                    MessageHelper.info(ctx.getSource(), Constants.HELP_TEXT);
                    return 1;
                }))

                // /hologram list [page]
                .then(Commands.literal("list")
                        .executes(ctx -> runList(mod, ctx.getSource(), 1))
                        .then(Commands.argument("page", IntegerArgumentType.integer(1))
                                .executes(ctx -> runList(mod, ctx.getSource(), IntegerArgumentType.getInteger(ctx, "page")))))

                // /hologram nearby <range>
                .then(Commands.literal("nearby")
                        .then(Commands.argument("range", IntegerArgumentType.integer(1))
                                .executes(ctx -> runNearby(mod, ctx.getSource(), IntegerArgumentType.getInteger(ctx, "range")))))

                // /hologram create <type> <name>
                .then(Commands.literal("create")
                        .then(Commands.argument("type", StringArgumentType.word())
                                .suggests(typeSuggestions)
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .executes(ctx -> runCreate(
                                                mod,
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "type"),
                                                StringArgumentType.getString(ctx, "name")
                                        )))))

                // /hologram remove <hologram>
                .then(Commands.literal("remove")
                        .then(Commands.argument("hologram", StringArgumentType.word())
                                .suggests(holoNameSuggestions)
                                .executes(ctx -> runRemove(mod, ctx.getSource(), StringArgumentType.getString(ctx, "hologram")))))

                // /hologram info <hologram>
                .then(Commands.literal("info")
                        .then(Commands.argument("hologram", StringArgumentType.word())
                                .suggests(holoNameSuggestions)
                                .executes(ctx -> runInfo(mod, ctx.getSource(), StringArgumentType.getString(ctx, "hologram")))))

                // /hologram teleport <hologram>
                .then(Commands.literal("teleport")
                        .then(Commands.argument("hologram", StringArgumentType.word())
                                .suggests(holoNameSuggestions)
                                .executes(ctx -> runTeleport(mod, ctx.getSource(), StringArgumentType.getString(ctx, "hologram")))))

                // /hologram copy <hologram> <newName>
                .then(Commands.literal("copy")
                        .then(Commands.argument("hologram", StringArgumentType.word())
                                .suggests(holoNameSuggestions)
                                .then(Commands.argument("newName", StringArgumentType.word())
                                        .executes(ctx -> runCopy(
                                                mod,
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "hologram"),
                                                StringArgumentType.getString(ctx, "newName")
                                        )))))

                // /hologram edit <hologram> ...
                .then(Commands.literal("edit")
                        .then(Commands.argument("hologram", StringArgumentType.word())
                                .suggests(holoNameSuggestions)

                                // position / moveHere
                                .then(Commands.literal("position").executes(ctx -> runMoveHere(mod, ctx)))
                                .then(Commands.literal("moveHere").executes(ctx -> runMoveHere(mod, ctx)))

                                // center
                                .then(Commands.literal("center").executes(ctx -> runCenter(mod, ctx)))

                                // moveTo <x> <y> <z> [yaw] [pitch] (supports ~ hologram-relative and ~~ player-relative)
                                .then(Commands.literal("moveTo")
                                        .then(Commands.argument("coords", StringArgumentType.greedyString()).suggests(coordSuggestions)
                                                .executes(ctx -> runMoveToRaw(mod, ctx, StringArgumentType.getString(ctx, "coords")))))

                                // rotate <degrees> (supports ~ and ~~)
                                .then(Commands.literal("rotate")
                                        .then(Commands.argument("degrees", StringArgumentType.greedyString()).suggests(coordSuggestions)
                                                .executes(ctx -> runRotate(mod, ctx, StringArgumentType.getString(ctx, "degrees").trim()))))

                                // rotatepitch <degrees> (supports ~ and ~~)
                                .then(Commands.literal("rotatepitch")
                                        .then(Commands.argument("degrees", StringArgumentType.greedyString()).suggests(coordSuggestions)
                                                .executes(ctx -> runRotatePitch(mod, ctx, StringArgumentType.getString(ctx, "degrees").trim()))))

                                // billboard <mode>
                                .then(Commands.literal("billboard")
                                        .then(Commands.argument("billboard", StringArgumentType.word()).suggests(billboardSuggestions)
                                                .executes(ctx -> runBillboard(mod, ctx, StringArgumentType.getString(ctx, "billboard")))))

                                // scale <x> [y] [z]
                                .then(Commands.literal("scale")
                                        .then(Commands.argument("x", FloatArgumentType.floatArg())
                                                .executes(ctx -> {
                                                    float v = FloatArgumentType.getFloat(ctx, "x");
                                                    return runScale(mod, ctx, v, v, v);
                                                })
                                                .then(Commands.argument("y", FloatArgumentType.floatArg())
                                                        .then(Commands.argument("z", FloatArgumentType.floatArg())
                                                                .executes(ctx -> runScale(
                                                                        mod,
                                                                        ctx,
                                                                        FloatArgumentType.getFloat(ctx, "x"),
                                                                        FloatArgumentType.getFloat(ctx, "y"),
                                                                        FloatArgumentType.getFloat(ctx, "z")
                                                                ))))))

                                // translate <x> [y] [z]
                                .then(Commands.literal("translate")
                                        .then(Commands.argument("x", FloatArgumentType.floatArg())
                                                .executes(ctx -> {
                                                    float v = FloatArgumentType.getFloat(ctx, "x");
                                                    return runTranslate(mod, ctx, v, v, v);
                                                })
                                                .then(Commands.argument("y", FloatArgumentType.floatArg())
                                                        .then(Commands.argument("z", FloatArgumentType.floatArg())
                                                                .executes(ctx -> runTranslate(
                                                                        mod,
                                                                        ctx,
                                                                        FloatArgumentType.getFloat(ctx, "x"),
                                                                        FloatArgumentType.getFloat(ctx, "y"),
                                                                        FloatArgumentType.getFloat(ctx, "z")
                                                                ))))))

                                // visibilityDistance <blocks>
                                .then(Commands.literal("visibilityDistance")
                                        .then(Commands.argument("distance", IntegerArgumentType.integer())
                                                .executes(ctx -> runVisibilityDistance(mod, ctx, IntegerArgumentType.getInteger(ctx, "distance")))))

                                // visibility <ALL|PERMISSION_REQUIRED|MANUAL>
                                .then(Commands.literal("visibility")
                                        .then(Commands.argument("visibility", StringArgumentType.word()).suggests(visibilitySuggestions)
                                                .executes(ctx -> runVisibility(mod, ctx, StringArgumentType.getString(ctx, "visibility")))))

                                // shadowRadius <value>
                                .then(Commands.literal("shadowRadius")
                                        .then(Commands.argument("radius", FloatArgumentType.floatArg())
                                                .executes(ctx -> runShadowRadius(mod, ctx, FloatArgumentType.getFloat(ctx, "radius")))))

                                // shadowStrength <value>
                                .then(Commands.literal("shadowStrength")
                                        .then(Commands.argument("strength", FloatArgumentType.floatArg())
                                                .executes(ctx -> runShadowStrength(mod, ctx, FloatArgumentType.getFloat(ctx, "strength")))))

                                // brightness <block|sky> <0-15>
                                .then(Commands.literal("brightness")
                                        .then(Commands.argument("type", StringArgumentType.word()).suggests(brightnessTypeSuggestions)
                                                .then(Commands.argument("value", IntegerArgumentType.integer(0, 15)).suggests(brightnessValueSuggestions)
                                                        .executes(ctx -> runBrightness(
                                                                mod,
                                                                ctx,
                                                                StringArgumentType.getString(ctx, "type"),
                                                                IntegerArgumentType.getInteger(ctx, "value")
                                                        )))))

                                // background <color> (supports #RRGGBB, #AARRGGBB, transparent, reset, named colors)
                                .then(Commands.literal("background")
                                        .then(Commands.argument("color", StringArgumentType.greedyString()).suggests(backgroundSuggestions)
                                                .executes(ctx -> runBackground(mod, ctx, StringArgumentType.getString(ctx, "color").trim()))))

                                // textShadow <true|false>
                                .then(Commands.literal("textShadow")
                                        .then(Commands.argument("enabled", StringArgumentType.word()).suggests(boolSuggestions)
                                                .executes(ctx -> runTextShadow(mod, ctx, StringArgumentType.getString(ctx, "enabled")))))

                                // textAlignment <center|left|right>
                                .then(Commands.literal("textAlignment")
                                        .then(Commands.argument("alignment", StringArgumentType.word()).suggests(alignmentSuggestions)
                                                .executes(ctx -> runTextAlignment(mod, ctx, StringArgumentType.getString(ctx, "alignment")))))

                                // seeThrough <true|false>
                                .then(Commands.literal("seeThrough")
                                        .then(Commands.argument("enabled", StringArgumentType.word()).suggests(boolSuggestions)
                                                .executes(ctx -> runSeeThrough(mod, ctx, StringArgumentType.getString(ctx, "enabled")))))

                                // updateTextInterval <interval>
                                .then(Commands.literal("updateTextInterval")
                                        .then(Commands.argument("interval", StringArgumentType.word()).suggests(intervalSuggestions)
                                                .executes(ctx -> runUpdateTextInterval(mod, ctx, StringArgumentType.getString(ctx, "interval")))))

                                // addLine <text...>
                                .then(Commands.literal("addLine")
                                        .then(Commands.argument("text", StringArgumentType.greedyString())
                                                .executes(ctx -> runAddLine(mod, ctx, StringArgumentType.getString(ctx, "text")))))

                                // setLine <line> <text...>
                                .then(Commands.literal("setLine")
                                        .then(Commands.argument("line", IntegerArgumentType.integer(1)).suggests(lineIndexSuggestions)
                                                .then(Commands.argument("text", StringArgumentType.greedyString()).suggests(existingLineTextSuggestions)
                                                        .executes(ctx -> runSetLine(
                                                                mod,
                                                                ctx,
                                                                IntegerArgumentType.getInteger(ctx, "line"),
                                                                StringArgumentType.getString(ctx, "text")
                                                        )))))

                                // removeLine <line>
                                .then(Commands.literal("removeLine")
                                        .then(Commands.argument("line", IntegerArgumentType.integer(1)).suggests(lineIndexSuggestions)
                                                .executes(ctx -> runRemoveLine(mod, ctx, IntegerArgumentType.getInteger(ctx, "line")))))

                                // insertBefore <line> <text...>
                                .then(Commands.literal("insertBefore")
                                        .then(Commands.argument("line", IntegerArgumentType.integer(1)).suggests(lineIndexSuggestions)
                                                .then(Commands.argument("text", StringArgumentType.greedyString())
                                                        .executes(ctx -> runInsertBefore(
                                                                mod,
                                                                ctx,
                                                                IntegerArgumentType.getInteger(ctx, "line"),
                                                                StringArgumentType.getString(ctx, "text")
                                                        )))))

                                // insertAfter <line> <text...>
                                .then(Commands.literal("insertAfter")
                                        .then(Commands.argument("line", IntegerArgumentType.integer(0)).suggests(lineIndexSuggestions)
                                                .then(Commands.argument("text", StringArgumentType.greedyString())
                                                        .executes(ctx -> runInsertAfter(
                                                                mod,
                                                                ctx,
                                                                IntegerArgumentType.getInteger(ctx, "line"),
                                                                StringArgumentType.getString(ctx, "text")
                                                        )))))

                                // block <block_id>
                                .then(Commands.literal("block")
                                        .then(Commands.argument("block", StringArgumentType.greedyString()).suggests(blockSuggestions)
                                                .executes(ctx -> runBlock(mod, ctx, StringArgumentType.getString(ctx, "block")))))

                                // item [item_id]
                                .then(Commands.literal("item")
                                        .executes(ctx -> runItemFromHand(mod, ctx))
                                        .then(Commands.argument("item", StringArgumentType.greedyString()).suggests(itemSuggestions)
                                                .executes(ctx -> runItemById(mod, ctx, StringArgumentType.getString(ctx, "item")))))

                                // linkWithNpc / unlinkWithNpc
                                .then(Commands.literal("linkWithNpc")
                                        .then(Commands.argument("npcName", StringArgumentType.word())
                                                .executes(ctx -> runLinkWithNpc(mod, ctx, StringArgumentType.getString(ctx, "npcName")))))
                                .then(Commands.literal("unlinkWithNpc")
                                        .executes(ctx -> runUnlinkWithNpc(mod, ctx)))
                        )
                );
    }

    // ==================== Top-level Actions ====================

    private static int runList(@NotNull FancyHolograms mod, @NotNull CommandSourceStack source, int page) {
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.list")) {
            MessageHelper.error(source, "You don't have the required permission to list the holograms");
            return 0;
        }

        Collection<Hologram> holograms = mod.getHologramsManager().getPersistentHolograms();
        if (holograms.isEmpty()) {
            MessageHelper.warning(source, "There are no holograms. Use '/hologram create' to create one");
            return 1;
        }

        int pages = (holograms.size() - 1) / 10 + 1;
        if (page > pages) {
            MessageHelper.error(source, "Page " + page + " does not exist");
            return 0;
        }

        MessageHelper.info(source, "<b>List of holograms:</b>");
        MessageHelper.info(source, "<b>Page " + page + "/" + pages + "</b>");
        holograms.stream()
                .skip((page - 1) * 10L)
                .limit(10)
                .forEach(holo -> {
                    HologramLocation loc = holo.getData().getLocation();
                    MessageHelper.info(source,
                            "<hover:show_text:'<gray><i>Click to teleport</i></gray>'><click:run_command:'%s'> - %s (%s/%s/%s in %s)</click></hover>"
                                    .formatted(
                                            "/hologram teleport " + holo.getData().getName(),
                                            holo.getData().getName(),
                                            Constants.DECIMAL_FORMAT.format(loc.x()),
                                            Constants.DECIMAL_FORMAT.format(loc.y()),
                                            Constants.DECIMAL_FORMAT.format(loc.z()),
                                            loc.getWorldName()
                                    ));
                });
        return 1;
    }

    private static int runNearby(@NotNull FancyHolograms mod, @NotNull CommandSourceStack source, int range) {
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.nearby")) {
            MessageHelper.error(source, "You don't have the required permission to see nearby holograms");
            return 0;
        }
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            MessageHelper.error(source, "This is a player only command.");
            return 0;
        }

        List<Map.Entry<Hologram, Double>> nearby = mod.getHologramsManager().getPersistentHolograms().stream()
                .filter(holo -> holo.getData().getLocation().isSameWorld(player.level()))
                .map(holo -> Map.entry(holo, holo.getData().getLocation().distance(player)))
                .filter(entry -> entry.getValue() <= range)
                .sorted(Comparator.comparingDouble(Map.Entry::getValue))
                .toList();

        if (nearby.isEmpty()) {
            MessageHelper.error(source, "There are no nearby holograms in a radius of " + range + " blocks.");
            return 1;
        }

        MessageHelper.info(source, "<b>Holograms nearby (" + range + " radius)</b>");
        for (var entry : nearby) {
            Hologram holo = entry.getKey();
            HologramLocation loc = holo.getData().getLocation();
            MessageHelper.info(source,
                    "<hover:show_text:'<gray><i>Click to teleport</i></gray>'><click:run_command:'%s'> - %s (%s/%s/%s in %s, %s blocks away)</click></hover>"
                            .formatted(
                                    "/hologram teleport " + holo.getData().getName(),
                                    holo.getData().getName(),
                                    Constants.DECIMAL_FORMAT.format(loc.x()),
                                    Constants.DECIMAL_FORMAT.format(loc.y()),
                                    Constants.DECIMAL_FORMAT.format(loc.z()),
                                    loc.getWorldName(),
                                    Constants.DECIMAL_FORMAT.format(entry.getValue())
                            ));
        }
        return 1;
    }

    private static int runCreate(@NotNull FancyHolograms mod, @NotNull CommandSourceStack source, @NotNull String typeStr, @NotNull String name) {
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.create")) {
            MessageHelper.error(source, "You don't have the required permission to create a hologram");
            return 0;
        }
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            MessageHelper.error(source, "You must be a player to use this command");
            return 0;
        }

        HologramType type = HologramType.getByName(typeStr);
        if (type == null) {
            MessageHelper.error(source, "Could not find type: " + typeStr);
            return 0;
        }

        if (mod.getHologramsManager().getHologram(name).isPresent()) {
            MessageHelper.error(source, "There already exists a hologram with this name");
            return 0;
        }

        if (name.contains(".")) {
            MessageHelper.error(source, "The name of the hologram cannot contain a dot");
            return 0;
        }

        HologramLocation loc = HologramLocation.fromPlayer(player);
        DisplayHologramData displayData = switch (type) {
            case TEXT -> new TextHologramData(name, loc);
            case ITEM -> {
                ItemHologramData d = new ItemHologramData(name, loc);
                d.setBillboard(Display.BillboardConstraints.FIXED);
                yield d;
            }
            case BLOCK -> {
                BlockHologramData d = new BlockHologramData(name, loc);
                d.setBillboard(Display.BillboardConstraints.FIXED);
                yield d;
            }
        };

        Hologram holo = mod.getHologramsManager().create(displayData);
        if (!new HologramCreateEvent(holo, source).callEvent()) {
            MessageHelper.error(source, "Creating the hologram was cancelled");
            return 0;
        }

        mod.getHologramsManager().addHologram(holo);
        if (mod.getServer() != null) {
            for (ServerPlayer online : mod.getServer().getPlayerList().getPlayers()) {
                holo.forceUpdateShownStateFor(online);
            }
        }

        if (mod.getHologramConfiguration().isSaveOnChangedEnabled()) {
            mod.getHologramsManager().saveHologramAsync(holo);
        }

        MessageHelper.success(source, "Created the hologram");
        return 1;
    }

    private static int runRemove(@NotNull FancyHolograms mod, @NotNull CommandSourceStack source, @NotNull String name) {
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.remove")) {
            MessageHelper.error(source, "You don't have the required permission to remove a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, name);
        if (hologram == null) return 0;

        if (!new HologramDeleteEvent(hologram, source).callEvent()) {
            MessageHelper.error(source, "Removing the hologram was cancelled");
            return 0;
        }

        mod.getHologramsManager().removeHologram(hologram);
        MessageHelper.success(source, "Removed the hologram");
        return 1;
    }

    private static int runInfo(@NotNull FancyHolograms mod, @NotNull CommandSourceStack source, @NotNull String name) {
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.info")) {
            MessageHelper.error(source, "You don't have the required permission to view the info of a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, name);
        if (hologram == null) return 0;

        HologramData data = hologram.getData();
        HologramLocation loc = data.getLocation();

        MessageHelper.info(source, "<b>Information about the " + data.getName() + " hologram:</b>");
        MessageHelper.info(source, "Name: <gray>" + data.getName());
        MessageHelper.info(source, "Type: <gray>" + data.getType().name());
        MessageHelper.info(source, "Location: <gray>" + loc.getWorldName() + " "
                + Constants.COORDINATES_DECIMAL_FORMAT.format(loc.x()) + " / "
                + Constants.COORDINATES_DECIMAL_FORMAT.format(loc.y()) + " / "
                + Constants.COORDINATES_DECIMAL_FORMAT.format(loc.z()));
        MessageHelper.info(source, "Visibility: <gray>" + data.getVisibility().name());
        MessageHelper.info(source, "Visibility distance: <gray>" + data.getVisibilityDistance() + " blocks");

        if (data instanceof DisplayHologramData dd) {
            Vector3f scale = dd.getScale();
            if (scale.x() == scale.y() && scale.y() == scale.z()) {
                MessageHelper.info(source, "Scale: <gray>x" + scale.x());
            } else {
                MessageHelper.info(source, "Scale: <gray>" + scale.x() + ", " + scale.y() + ", " + scale.z());
            }
            MessageHelper.info(source, "Billboard: <gray>" + dd.getBillboard().name());
            MessageHelper.info(source, "Shadow radius: <gray>" + dd.getShadowRadius());
            MessageHelper.info(source, "Shadow strength: <gray>" + dd.getShadowStrength());
            if (dd.getBrightness() != null) {
                MessageHelper.info(source, "Brightness: <gray>block=" + dd.getBrightness().block() + ", sky=" + dd.getBrightness().sky());
            }
        }

        if (data.getLinkedNpcName() != null) {
            MessageHelper.info(source, "Linked npc: <gray>" + data.getLinkedNpcName());
        }

        switch (data) {
            case TextHologramData textData -> {
                MessageHelper.info(source, "Text:");
                for (String line : textData.getText()) {
                    MessageHelper.info(source, " <reset>" + line);
                }
                if (textData.getBackground() != null) {
                    MessageHelper.info(source, "Background: <gray>" + textData.getBackground().toConfigString());
                } else {
                    MessageHelper.info(source, "Background: <gray>default");
                }
                MessageHelper.info(source, "Text alignment: <gray>" + textData.getTextAlignment().name());
                MessageHelper.info(source, "See through: <gray>" + (textData.isSeeThrough() ? "enabled" : "disabled"));
                MessageHelper.info(source, "Text shadow: <gray>" + (textData.hasTextShadow() ? "enabled" : "disabled"));
                if (textData.getTextUpdateInterval() < 1) {
                    MessageHelper.info(source, "Update text interval: <gray>not updating");
                } else {
                    MessageHelper.info(source, "Update text interval: <gray>" + textData.getTextUpdateInterval() + " ms");
                }
            }
            case BlockHologramData blockData ->
                    MessageHelper.info(source, "Block: <gray>" + blockData.getBlockIdString());
            case ItemHologramData itemData ->
                    MessageHelper.info(source, "Item: <gray>" + BuiltInRegistries.ITEM.getKey(itemData.getItemStack().getItem()));
            default -> {
            }
        }

        return 1;
    }

    private static int runTeleport(@NotNull FancyHolograms mod, @NotNull CommandSourceStack source, @NotNull String name) {
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.teleport")) {
            MessageHelper.error(source, "You don't have the required permission to teleport to a hologram");
            return 0;
        }
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            MessageHelper.error(source, "You must be a player to use this command");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, name);
        if (hologram == null) return 0;

        HologramLocation loc = hologram.getData().getLocation();
        ServerLevel targetLevel = loc.getLevel();
        if (targetLevel == null) {
            MessageHelper.error(source, "Could not teleport to the hologram (world not loaded)");
            return 0;
        }

        player.teleportTo(targetLevel, loc.x(), loc.y(), loc.z(), Set.of(), loc.getYaw(), loc.getPitch(), true);
        MessageHelper.success(source, "Teleported you to the hologram");
        return 1;
    }

    private static int runCopy(@NotNull FancyHolograms mod, @NotNull CommandSourceStack source, @NotNull String existingName, @NotNull String newName) {
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.copy")) {
            MessageHelper.error(source, "You don't have the required permission to clone a hologram");
            return 0;
        }
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            MessageHelper.error(source, "You must be a player to use this command");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, existingName);
        if (hologram == null) return 0;

        if (mod.getHologramsManager().getHologram(newName).isPresent()) {
            MessageHelper.error(source, "There already exists a hologram with this name");
            return 0;
        }
        if (newName.contains(".")) {
            MessageHelper.error(source, "The name of the hologram cannot contain a dot");
            return 0;
        }

        HologramData data = hologram.getData().copy(newName);
        HologramLocation origLoc = data.getLocation();
        HologramLocation newLoc = HologramLocation.fromPlayer(player);
        newLoc.setYaw(origLoc.getYaw());
        newLoc.setPitch(origLoc.getPitch());
        data.setLocation(newLoc);

        Hologram copy = mod.getHologramsManager().create(data);
        if (!new HologramCreateEvent(copy, source).callEvent()) {
            MessageHelper.error(source, "Creating the copied hologram was cancelled");
            return 0;
        }

        mod.getHologramsManager().addHologram(copy);
        if (mod.getServer() != null) {
            for (ServerPlayer online : mod.getServer().getPlayerList().getPlayers()) {
                copy.forceUpdateShownStateFor(online);
            }
        }
        if (mod.getHologramConfiguration().isSaveOnChangedEnabled()) {
            mod.getHologramsManager().saveHologramAsync(copy);
        }

        MessageHelper.success(source, "Copied the hologram");
        return 1;
    }

    // ==================== Edit Actions ====================

    private static int runMoveHere(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            MessageHelper.error(source, "You must be a player to use this command");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;

        if (hologram.getData().getLinkedNpcName() != null) {
            MessageHelper.error(source, "This hologram is linked with an NPC");
            MessageHelper.error(source, "To unlink: /hologram edit " + hologram.getData().getName() + " unlinkWithNpc");
            return 0;
        }
        return setLocation(mod, source, hologram, HologramLocation.fromPlayer(player), false) ? 1 : 0;
    }

    private static int runCenter(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.center")) {
            MessageHelper.error(source, "You don't have the required permission to center a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;

        HologramLocation loc = hologram.getData().getLocation();
        loc.set(Math.floor(loc.x()) + 0.5, loc.y(), Math.floor(loc.z()) + 0.5);
        hologram.getData().setLocation(loc);
        finishEdit(mod, source, hologram);

        MessageHelper.success(source, "Centered the hologram to %s/%s/%s %s° %s°".formatted(
                Constants.COORDINATES_DECIMAL_FORMAT.format(loc.x()),
                Constants.COORDINATES_DECIMAL_FORMAT.format(loc.y()),
                Constants.COORDINATES_DECIMAL_FORMAT.format(loc.z()),
                Constants.COORDINATES_DECIMAL_FORMAT.format((loc.getYaw() + 180f) % 360f),
                Constants.COORDINATES_DECIMAL_FORMAT.format(loc.getPitch() % 360f)
        ));
        return 1;
    }

    private static int runMoveToRaw(
            @NotNull FancyHolograms mod,
            @NotNull CommandContext<CommandSourceStack> ctx,
            @NotNull String rawCoords
    ) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.move_to")) {
            MessageHelper.error(source, "You don't have the required permission to move a hologram");
            return 0;
        }
        String[] parts = rawCoords.trim().split("\\s+");
        if (parts.length < 3) {
            MessageHelper.error(source, "Usage: /hologram edit <name> moveTo <x> <y> <z> [yaw] [pitch]");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;

        HologramLocation holoLoc = hologram.getData().getLocation();
        ServerPlayer player = source.getPlayer();
        HologramLocation callerLoc = player != null ? HologramLocation.fromPlayer(player) : holoLoc;
        ServerLevel targetWorld = player != null ? player.level() : holoLoc.getLevel();
        String worldName = targetWorld != null ? WorldHelper.getWorldName(targetWorld) : holoLoc.getWorldName();

        Double x = calculateCoordinate(parts[0], holoLoc, callerLoc, HologramLocation::x);
        Double y = calculateCoordinate(parts[1], holoLoc, callerLoc, HologramLocation::y);
        Double z = calculateCoordinate(parts[2], holoLoc, callerLoc, HologramLocation::z);
        if (x == null || y == null || z == null) {
            MessageHelper.error(source, "Could not parse position");
            return 0;
        }

        HologramLocation target = new HologramLocation(worldName, x, y, z, holoLoc.getYaw(), holoLoc.getPitch());

        if (parts.length > 3) {
            Double yaw = calculateCoordinate(parts[3], holoLoc, callerLoc, l -> (double) (l.getYaw() + 180f));
            if (yaw == null) {
                MessageHelper.error(source, "Could not parse yaw");
                return 0;
            }
            target.setYaw(yaw.floatValue() - 180f);
        }
        if (parts.length > 4) {
            Double pitch = calculateCoordinate(parts[4], holoLoc, callerLoc, l -> (double) l.getPitch());
            if (pitch == null) {
                MessageHelper.error(source, "Could not parse pitch");
                return 0;
            }
            target.setPitch(pitch.floatValue());
        }

        return setLocation(mod, source, hologram, target, true) ? 1 : 0;
    }

    private static int runRotate(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, @NotNull String arg) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.rotate")) {
            MessageHelper.error(source, "You don't have the required permission to rotate a hologram");
            return 0;
        }
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            MessageHelper.error(source, "You must be a player to use this command");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;

        HologramLocation loc = hologram.getData().getLocation();
        Double yaw = calculateCoordinate(arg, loc, HologramLocation.fromPlayer(player), l -> (double) (l.getYaw() + 180f));
        if (yaw == null) {
            MessageHelper.error(source, "Could not parse rotation");
            return 0;
        }
        loc.setYaw(yaw.floatValue() - 180f);
        return setLocation(mod, source, hologram, loc, true) ? 1 : 0;
    }

    private static int runRotatePitch(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, @NotNull String arg) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.rotate_pitch")) {
            MessageHelper.error(source, "You don't have the required permission to rotate a hologram");
            return 0;
        }
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            MessageHelper.error(source, "You must be a player to use this command");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;

        HologramLocation loc = hologram.getData().getLocation();
        Double pitch = calculateCoordinate(arg, loc, HologramLocation.fromPlayer(player), l -> (double) l.getPitch());
        if (pitch == null) {
            MessageHelper.error(source, "Could not parse pitch rotation");
            return 0;
        }
        loc.setPitch(pitch.floatValue());
        return setLocation(mod, source, hologram, loc, true) ? 1 : 0;
    }

    private static int runBillboard(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, @NotNull String mode) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.billboard")) {
            MessageHelper.error(source, "You don't have the required permission to change the billboard of a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        if (!(hologram.getData() instanceof DisplayHologramData dd)) {
            MessageHelper.error(source, "This command can only be used on display holograms");
            return 0;
        }

        Display.BillboardConstraints billboard = switch (mode.toLowerCase(Locale.ROOT)) {
            case "fixed" -> Display.BillboardConstraints.FIXED;
            case "vertical" -> Display.BillboardConstraints.VERTICAL;
            case "horizontal" -> Display.BillboardConstraints.HORIZONTAL;
            case "center" -> Display.BillboardConstraints.CENTER;
            default -> null;
        };
        if (billboard == null) {
            MessageHelper.error(source, "Could not parse billboard");
            return 0;
        }
        if (billboard == dd.getBillboard()) {
            MessageHelper.warning(source, "This billboard is already set");
            return 0;
        }

        DisplayHologramData copied = dd.copy(dd.getName());
        copied.setBillboard(billboard);
        if (!callModificationEvent(hologram, source, copied, HologramUpdateEvent.HologramModification.BILLBOARD)) {
            return 0;
        }

        dd.setBillboard(copied.getBillboard());
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Changed the billboard to " + capitalize(billboard.name()));
        return 1;
    }

    private static int runScale(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, float x, float y, float z) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.scale")) {
            MessageHelper.error(source, "You don't have the required permission to change the scale of a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        if (!(hologram.getData() instanceof DisplayHologramData dd)) {
            MessageHelper.error(source, "This command can only be used on display holograms");
            return 0;
        }

        Vector3f current = dd.getScale();
        if (Float.compare(x, current.x) == 0 && Float.compare(y, current.y) == 0 && Float.compare(z, current.z) == 0) {
            MessageHelper.warning(source, "This hologram is already at this scale");
            return 0;
        }

        DisplayHologramData copied = dd.copy(dd.getName());
        copied.setScale(new Vector3f(x, y, z));
        if (!callModificationEvent(hologram, source, copied, HologramUpdateEvent.HologramModification.SCALE)) {
            return 0;
        }

        dd.setScale(copied.getScale());
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Changed scale to " + x + ", " + y + ", " + z);
        return 1;
    }

    private static int runTranslate(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, float x, float y, float z) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.translate")) {
            MessageHelper.error(source, "You don't have the required permission to change the translation of a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        if (!(hologram.getData() instanceof DisplayHologramData dd)) {
            MessageHelper.error(source, "This command can only be used on display holograms");
            return 0;
        }

        Vector3f current = dd.getTranslation();
        if (Float.compare(x, current.x) == 0 && Float.compare(y, current.y) == 0 && Float.compare(z, current.z) == 0) {
            MessageHelper.warning(source, "This hologram is already at this translation");
            return 0;
        }

        DisplayHologramData copied = dd.copy(dd.getName());
        copied.setTranslation(new Vector3f(x, y, z));
        if (!callModificationEvent(hologram, source, copied, HologramUpdateEvent.HologramModification.TRANSLATION)) {
            return 0;
        }

        dd.setTranslation(copied.getTranslation());
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Changed translation to " + x + ", " + y + ", " + z);
        return 1;
    }

    private static int runVisibilityDistance(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, int dist) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.visibility_distance")) {
            MessageHelper.error(source, "You don't have the required permission to edit a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;

        int resolved = dist <= 0 ? -1 : dist;
        if (resolved == hologram.getData().getRawVisibilityDistance()) {
            MessageHelper.warning(source, "This hologram already has this visibility distance");
            return 0;
        }

        HologramData copied = hologram.getData().copy(hologram.getName());
        copied.setVisibilityDistance(resolved);
        if (!callModificationEvent(hologram, source, copied, HologramUpdateEvent.HologramModification.UPDATE_VISIBILITY_DISTANCE)) {
            return 0;
        }

        hologram.getData().setVisibilityDistance(copied.getRawVisibilityDistance());
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Changed visibility distance");
        return 1;
    }

    private static int runVisibility(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, @NotNull String raw) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.visibility")) {
            MessageHelper.error(source, "You don't have the required permission to edit a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;

        var optVis = Visibility.byString(raw);
        if (optVis.isEmpty()) {
            MessageHelper.error(source, "Invalid visibility mode. Valid: ALL, PERMISSION_REQUIRED, MANUAL");
            return 0;
        }
        Visibility vis = optVis.get();
        if (hologram.getData().getVisibility() == vis) {
            MessageHelper.warning(source, "This hologram already has visibility set to " + vis);
            return 0;
        }

        hologram.getData().setVisibility(vis);
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Changed visibility to " + vis);
        return 1;
    }

    private static int runShadowRadius(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, float radius) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.shadow_radius")) {
            MessageHelper.error(source, "You don't have the required permission to edit a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        if (!(hologram.getData() instanceof DisplayHologramData dd)) {
            MessageHelper.error(source, "This command can only be used on display holograms");
            return 0;
        }
        if (Float.compare(radius, dd.getShadowRadius()) == 0) {
            MessageHelper.warning(source, "This hologram already has this shadow radius");
            return 0;
        }

        DisplayHologramData copied = dd.copy(dd.getName());
        copied.setShadowRadius(radius);
        if (!callModificationEvent(hologram, source, copied, HologramUpdateEvent.HologramModification.SHADOW_RADIUS)) {
            return 0;
        }

        dd.setShadowRadius(copied.getShadowRadius());
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Changed shadow radius");
        return 1;
    }

    private static int runShadowStrength(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, float strength) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.shadow_strength")) {
            MessageHelper.error(source, "You don't have the required permission to edit a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        if (!(hologram.getData() instanceof DisplayHologramData dd)) {
            MessageHelper.error(source, "This command can only be used on display holograms");
            return 0;
        }
        if (Float.compare(strength, dd.getShadowStrength()) == 0) {
            MessageHelper.warning(source, "This hologram already has this shadow strength");
            return 0;
        }

        DisplayHologramData copied = dd.copy(dd.getName());
        copied.setShadowStrength(strength);
        if (!callModificationEvent(hologram, source, copied, HologramUpdateEvent.HologramModification.SHADOW_STRENGTH)) {
            return 0;
        }

        dd.setShadowStrength(copied.getShadowStrength());
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Changed shadow strength");
        return 1;
    }

    private static int runBrightness(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, @NotNull String type, int value) {
        CommandSourceStack source = ctx.getSource();
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        if (!(hologram.getData() instanceof DisplayHologramData dd)) {
            MessageHelper.error(source, "This command can only be used on display holograms");
            return 0;
        }

        if (!type.equalsIgnoreCase("block") && !type.equalsIgnoreCase("sky")) {
            MessageHelper.error(source, "Invalid brightness type, valid options are BLOCK or SKY");
            return 0;
        }

        Brightness current = dd.getBrightness();
        int block = type.equalsIgnoreCase("block") ? value : (current == null ? 0 : current.block());
        int sky = type.equalsIgnoreCase("sky") ? value : (current == null ? 0 : current.sky());
        dd.setBrightness(new Brightness(block, sky));
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Changed " + type.toLowerCase(Locale.ROOT) + " brightness to " + value);
        return 1;
    }

    private static int runBackground(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, @NotNull String colorArg) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.background")) {
            MessageHelper.error(source, "You don't have the required permission to change the background of a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        if (!(hologram.getData() instanceof TextHologramData textData)) {
            MessageHelper.error(source, "This command can only be used on text holograms");
            return 0;
        }

        String lower = colorArg.toLowerCase(Locale.ROOT);
        HologramColor bg;
        if (lower.equals("reset") || lower.equals("default")) {
            bg = null;
        } else {
            bg = HologramColor.parse(lower);
            if (bg == null) {
                MessageHelper.error(source, "Could not parse background color");
                return 0;
            }
        }

        if (Objects.equals(bg, textData.getBackground())) {
            MessageHelper.warning(source, "This hologram already has this background color");
            return 0;
        }

        TextHologramData copied = textData.copy(textData.getName());
        copied.setBackground(bg);
        if (!callModificationEvent(hologram, source, copied, HologramUpdateEvent.HologramModification.BACKGROUND)) {
            return 0;
        }

        textData.setBackground(copied.getBackground());
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Changed background color");
        return 1;
    }

    private static int runTextShadow(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, @NotNull String arg) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.text_shadow")) {
            MessageHelper.error(source, "You don't have the required permission to edit a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        if (!(hologram.getData() instanceof TextHologramData textData)) {
            MessageHelper.error(source, "This command can only be used on text holograms");
            return 0;
        }

        Boolean enabled = parseBool(arg);
        if (enabled == null) {
            MessageHelper.error(source, "Could not parse text shadow flag");
            return 0;
        }
        if (enabled == textData.hasTextShadow()) {
            MessageHelper.warning(source, "This hologram already has text shadow " + (enabled ? "enabled" : "disabled"));
            return 0;
        }

        TextHologramData copied = textData.copy(textData.getName());
        copied.setTextShadow(enabled);
        if (!callModificationEvent(hologram, source, copied, HologramUpdateEvent.HologramModification.TEXT_SHADOW)) {
            return 0;
        }

        textData.setTextShadow(copied.hasTextShadow());
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Changed text shadow");
        return 1;
    }

    private static int runTextAlignment(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, @NotNull String arg) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.text_alignment")) {
            MessageHelper.error(source, "You don't have the required permission to edit a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        if (!(hologram.getData() instanceof TextHologramData textData)) {
            MessageHelper.error(source, "This command can only be used on text holograms");
            return 0;
        }

        TextHologramData.TextAlignment alignment = TextHologramData.TextAlignment.byName(arg);
        if (alignment == null) {
            MessageHelper.error(source, "Could not parse text alignment");
            return 0;
        }
        if (alignment == textData.getTextAlignment()) {
            MessageHelper.warning(source, "This hologram already has this text alignment");
            return 0;
        }

        TextHologramData copied = textData.copy(textData.getName());
        copied.setTextAlignment(alignment);
        if (!callModificationEvent(hologram, source, copied, HologramUpdateEvent.HologramModification.TEXT_ALIGNMENT)) {
            return 0;
        }

        textData.setTextAlignment(copied.getTextAlignment());
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Changed text alignment");
        return 1;
    }

    private static int runSeeThrough(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, @NotNull String arg) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.see_through")) {
            MessageHelper.error(source, "You don't have the required permission to edit a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        if (!(hologram.getData() instanceof TextHologramData textData)) {
            MessageHelper.error(source, "This command can only be used on text holograms");
            return 0;
        }

        Boolean enabled = parseBool(arg);
        if (enabled == null) {
            MessageHelper.error(source, "Could not parse see through flag");
            return 0;
        }
        if (enabled == textData.isSeeThrough()) {
            MessageHelper.warning(source, "This hologram already has see through " + (enabled ? "enabled" : "disabled"));
            return 0;
        }

        TextHologramData copied = textData.copy(textData.getName());
        copied.setSeeThrough(enabled);
        if (!callModificationEvent(hologram, source, copied, HologramUpdateEvent.HologramModification.SEE_THROUGH)) {
            return 0;
        }

        textData.setSeeThrough(copied.isSeeThrough());
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Changed see through");
        return 1;
    }

    private static int runUpdateTextInterval(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, @NotNull String raw) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.text_interval")) {
            MessageHelper.error(source, "You don't have the required permission to edit a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        if (!(hologram.getData() instanceof TextHologramData textData)) {
            MessageHelper.error(source, "This command can only be used on text holograms");
            return 0;
        }

        String text = raw.toLowerCase(Locale.ROOT).trim();
        Integer interval;
        if (text.equals("never") || text.equals("off") || text.equals("none")) {
            interval = -1;
        } else {
            int multiplier = 1;
            String numPart = text;
            if (text.endsWith("s")) {
                multiplier = 1000;
                numPart = text.substring(0, text.length() - 1);
            } else if (text.endsWith("m")) {
                multiplier = 60_000;
                numPart = text.substring(0, text.length() - 1);
            }
            final int mult = multiplier;
            var parsed = NumberHelper.parseInt(numPart);
            interval = parsed.map(v -> v * mult).orElse(null);
        }

        if (interval == null) {
            MessageHelper.error(source, "Could not parse text update interval");
            return 0;
        }
        interval = Math.max(-1, interval);
        if (interval == textData.getTextUpdateInterval()) {
            MessageHelper.warning(source, "This hologram already has this text update interval");
            return 0;
        }

        TextHologramData copied = textData.copy(textData.getName());
        copied.setTextUpdateInterval(interval);
        if (!callModificationEvent(hologram, source, copied, HologramUpdateEvent.HologramModification.UPDATE_TEXT_INTERVAL)) {
            return 0;
        }

        textData.setTextUpdateInterval(copied.getTextUpdateInterval());
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Changed the text update interval");
        return 1;
    }

    private static int runAddLine(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, @NotNull String text) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.line.add")) {
            MessageHelper.error(source, "You don't have the required permission to add a line to this hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        return setLineInternal(mod, source, hologram, Integer.MAX_VALUE, text) ? 1 : 0;
    }

    private static int runSetLine(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, int lineNum, @NotNull String text) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.line.set")) {
            MessageHelper.error(source, "You don't have the required permission to set a line on this hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        return setLineInternal(mod, source, hologram, lineNum - 1, text) ? 1 : 0;
    }

    private static int runRemoveLine(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, int lineNum) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.line.remove")) {
            MessageHelper.error(source, "You don't have the required permission to remove a line from a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        return setLineInternal(mod, source, hologram, lineNum - 1, null) ? 1 : 0;
    }

    private static int runInsertBefore(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, int lineNum, @NotNull String text) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.insert_before")) {
            MessageHelper.error(source, "You don't have the required permission to edit a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        if (!(hologram.getData() instanceof TextHologramData textData)) {
            MessageHelper.error(source, "This command can only be used on text holograms");
            return 0;
        }

        List<String> lines = new ArrayList<>(textData.getText());
        int idx = Math.max(0, Math.min(lineNum - 1, lines.size()));
        lines.add(idx, text);

        TextHologramData copied = textData.copy(textData.getName());
        copied.setText(lines);
        if (!callModificationEvent(hologram, source, copied, HologramUpdateEvent.HologramModification.TEXT)) {
            return 0;
        }
        textData.setText(copied.getText());
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Inserted line");
        return 1;
    }

    private static int runInsertAfter(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, int lineNum, @NotNull String text) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.insert_after")) {
            MessageHelper.error(source, "You don't have the required permission to edit a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        if (!(hologram.getData() instanceof TextHologramData textData)) {
            MessageHelper.error(source, "This command can only be used on text holograms");
            return 0;
        }

        List<String> lines = new ArrayList<>(textData.getText());
        int idx = Math.max(0, Math.min(lineNum, lines.size()));
        lines.add(idx, text);

        TextHologramData copied = textData.copy(textData.getName());
        copied.setText(lines);
        if (!callModificationEvent(hologram, source, copied, HologramUpdateEvent.HologramModification.TEXT)) {
            return 0;
        }
        textData.setText(copied.getText());
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Inserted line");
        return 1;
    }

    private static int runBlock(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, @NotNull String blockArg) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.block")) {
            MessageHelper.error(source, "You don't have the required permission to change the block of this hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        if (!(hologram.getData() instanceof BlockHologramData blockData)) {
            MessageHelper.error(source, "This command can only be used on block holograms");
            return 0;
        }

        Block block = BlockHologramData.parseBlock(blockArg);
        if (block == null) {
            MessageHelper.error(source, "Could not find block type: " + blockArg);
            return 0;
        }
        if (block == blockData.getBlock()) {
            MessageHelper.warning(source, "This block is already set");
            return 0;
        }

        BlockHologramData copied = blockData.copy(blockData.getName());
        copied.setBlock(block);
        if (!callModificationEvent(hologram, source, copied, HologramUpdateEvent.HologramModification.BILLBOARD)) {
            return 0;
        }

        blockData.setBlock(copied.getBlock());
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Set block to '" + blockData.getBlockIdString() + "'");
        return 1;
    }

    private static int runItemFromHand(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.item")) {
            MessageHelper.error(source, "You don't have the required permission to edit a hologram");
            return 0;
        }
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            MessageHelper.error(source, "You must be a player to use this command without an item ID");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        if (!(hologram.getData() instanceof ItemHologramData itemData)) {
            MessageHelper.error(source, "This command can only be used on item holograms");
            return 0;
        }

        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            MessageHelper.error(source, "You need to hold an item in your hand");
            return 0;
        }

        return applyItemChange(mod, source, hologram, itemData, held);
    }

    private static int runItemById(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, @NotNull String itemArg) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.item")) {
            MessageHelper.error(source, "You don't have the required permission to edit a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;
        if (!(hologram.getData() instanceof ItemHologramData itemData)) {
            MessageHelper.error(source, "This command can only be used on item holograms");
            return 0;
        }

        Item item = ItemHologramData.parseItem(itemArg);
        if (item == null) {
            MessageHelper.error(source, "Could not find item type: " + itemArg);
            return 0;
        }
        return applyItemChange(mod, source, hologram, itemData, new ItemStack(item));
    }

    private static int applyItemChange(
            @NotNull FancyHolograms mod,
            @NotNull CommandSourceStack source,
            @NotNull Hologram hologram,
            @NotNull ItemHologramData itemData,
            @NotNull ItemStack stack
    ) {
        if (ItemStack.matches(stack, itemData.getItemStack())) {
            MessageHelper.warning(source, "This item is already set");
            return 0;
        }

        ItemHologramData copied = itemData.copy(itemData.getName());
        copied.setItemStack(stack);
        if (!callModificationEvent(hologram, source, copied, HologramUpdateEvent.HologramModification.BILLBOARD)) {
            return 0;
        }

        itemData.setItemStack(copied.getItemStack());
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Set the item to '" + BuiltInRegistries.ITEM.getKey(stack.getItem()) + "'");
        return 1;
    }

    private static int runLinkWithNpc(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx, @NotNull String npcName) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.link")) {
            MessageHelper.error(source, "You don't have the required permission to link a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;

        hologram.getData().setLinkedNpcName(npcName);
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Linked hologram with NPC '" + npcName + "'");
        return 1;
    }

    private static int runUnlinkWithNpc(@NotNull FancyHolograms mod, @NotNull CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.unlink")) {
            MessageHelper.error(source, "You don't have the required permission to unlink a hologram");
            return 0;
        }
        Hologram hologram = findHologram(mod, source, StringArgumentType.getString(ctx, "hologram"));
        if (hologram == null) return 0;

        if (hologram.getData().getLinkedNpcName() == null) {
            MessageHelper.error(source, "This hologram is not linked with an NPC");
            return 0;
        }

        hologram.getData().setLinkedNpcName(null);
        finishEdit(mod, source, hologram);
        MessageHelper.success(source, "Unlinked hologram with NPC");
        return 1;
    }

    // ==================== Shared Helpers ====================

    private static boolean setLineInternal(
            @NotNull FancyHolograms mod,
            @NotNull CommandSourceStack source,
            @NotNull Hologram hologram,
            int index,
            @Nullable String text
    ) {
        if (!(hologram.getData() instanceof TextHologramData textData)) {
            MessageHelper.error(source, "This command can only be used on text holograms");
            return false;
        }

        List<String> lines = new ArrayList<>(textData.getText());
        if (index >= lines.size()) {
            if (text == null) {
                MessageHelper.error(source, "Line " + (index + 1) + " does not exist");
                return false;
            }
            lines.add(text);
        } else if (text == null) {
            lines.remove(index);
        } else {
            lines.set(index, text);
        }

        TextHologramData copied = textData.copy(textData.getName());
        copied.setText(lines);
        if (!callModificationEvent(hologram, source, copied, HologramUpdateEvent.HologramModification.TEXT)) {
            return false;
        }

        textData.setText(copied.getText());
        finishEdit(mod, source, hologram);
        if (text == null) {
            MessageHelper.success(source, "Removed line " + (index + 1));
        } else {
            MessageHelper.success(source, "Changed text for line " + (Math.min(index, lines.size() - 1) + 1));
        }
        return true;
    }

    private static boolean setLocation(
            @NotNull FancyHolograms mod,
            @NotNull CommandSourceStack source,
            @NotNull Hologram hologram,
            @NotNull HologramLocation target,
            boolean applyRotation
    ) {
        if (!PermissionHelper.hasPermission(source, "fancyholograms.hologram.edit.move_here")) {
            MessageHelper.error(source, "You don't have the required permission to move a hologram");
            return false;
        }

        HologramData copied = hologram.getData().copy(hologram.getName());
        HologramLocation prev = copied.getLocation();
        HologramLocation newLoc = applyRotation
                ? target.copy()
                : new HologramLocation(target.getWorldName(), target.x(), target.y(), target.z(), prev.getYaw(), prev.getPitch());

        copied.setLocation(newLoc);
        if (!callModificationEvent(hologram, source, copied, HologramUpdateEvent.HologramModification.POSITION)) {
            return false;
        }

        boolean worldChanged = !WorldHelper.normalizeWorldName(prev.getWorldName())
                .equalsIgnoreCase(WorldHelper.normalizeWorldName(newLoc.getWorldName()));

        hologram.getData().setLocation(copied.getLocation());
        if (worldChanged && mod.getServer() != null) {
            for (ServerPlayer p : mod.getServer().getPlayerList().getPlayers()) {
                if (hologram.isViewer(p)) {
                    hologram.forceHideHologram(p);
                }
            }
            hologram.deleteHologram();
            hologram.createHologram();
            for (ServerPlayer p : mod.getServer().getPlayerList().getPlayers()) {
                hologram.forceUpdateShownStateFor(p);
            }
        }
        finishEdit(mod, source, hologram);

        MessageHelper.success(source, "Moved the hologram to %s/%s/%s %s° %s°".formatted(
                Constants.COORDINATES_DECIMAL_FORMAT.format(newLoc.x()),
                Constants.COORDINATES_DECIMAL_FORMAT.format(newLoc.y()),
                Constants.COORDINATES_DECIMAL_FORMAT.format(newLoc.z()),
                Constants.COORDINATES_DECIMAL_FORMAT.format((newLoc.getYaw() + 180f) % 360f),
                Constants.COORDINATES_DECIMAL_FORMAT.format(newLoc.getPitch() % 360f)
        ));
        return true;
    }

    private static @Nullable Double calculateCoordinate(
            @NotNull String text,
            @Nullable HologramLocation originLocation,
            @NotNull HologramLocation callerLocation,
            @NotNull Function<HologramLocation, Double> extractor
    ) {
        HologramLocation target = text.startsWith("~~") ? callerLocation : text.startsWith("~") ? originLocation : null;
        String stripped = text;
        while (stripped.startsWith("~")) {
            stripped = stripped.substring(1);
        }

        if (stripped.isEmpty()) {
            return target == null ? null : extractor.apply(target);
        }

        var parsed = NumberHelper.parseDouble(stripped);
        if (parsed.isEmpty()) {
            return null;
        }
        if (target == null) {
            return parsed.get();
        }
        return parsed.get() + extractor.apply(target);
    }

    private static @Nullable Hologram findHologram(@NotNull FancyHolograms mod, @NotNull CommandSourceStack source, @NotNull String name) {
        Hologram hologram = mod.getHologramsManager().getHologram(name).orElse(null);
        if (hologram == null) {
            MessageHelper.error(source, "Could not find hologram: '" + name + "'");
        }
        return hologram;
    }

    private static boolean callModificationEvent(
            @NotNull Hologram hologram,
            @NotNull CommandSourceStack source,
            @NotNull HologramData updatedData,
            @NotNull HologramUpdateEvent.HologramModification modification
    ) {
        boolean allowed = new HologramUpdateEvent(hologram, source, updatedData, modification).callEvent();
        if (!allowed) {
            MessageHelper.error(source, "Cancelled hologram modification");
        }
        return allowed;
    }

    private static void finishEdit(@NotNull FancyHolograms mod, @NotNull CommandSourceStack source, @NotNull Hologram hologram) {
        hologram.forceUpdate();
        hologram.refreshForViewersInWorld();
        if (source.getPlayer() != null) {
            hologram.forceUpdateShownStateFor(source.getPlayer());
        }
        hologram.getData().setHasChanges(false);

        if (mod.getHologramConfiguration().isSaveOnChangedEnabled()) {
            mod.getHologramsManager().saveHologramAsync(hologram);
        }
    }

    private static @Nullable Boolean parseBool(@NotNull String raw) {
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "true" -> Boolean.TRUE;
            case "false" -> Boolean.FALSE;
            default -> null;
        };
    }

    private static @NotNull String capitalize(@NotNull String s) {
        if (s.isEmpty()) return s;
        String lower = s.toLowerCase(Locale.ROOT);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }
}
