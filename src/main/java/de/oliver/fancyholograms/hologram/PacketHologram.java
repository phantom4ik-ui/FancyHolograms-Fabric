package de.oliver.fancyholograms.hologram;

import com.mojang.math.Transformation;
import de.oliver.fancyholograms.api.data.*;
import de.oliver.fancyholograms.api.events.HologramHideEvent;
import de.oliver.fancyholograms.api.events.HologramShowEvent;
import de.oliver.fancyholograms.api.hologram.Hologram;
import de.oliver.fancyholograms.mixin.SynchedEntityDataAccessor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Pure packet-based Display entity hologram implementation for Minecraft 26.3.
 * <p>
 * The backing {@link Display} entity is never added to the {@link ServerLevel}; it is solely
 * used to allocate a collision-free entity ID and build exact vanilla {@link SynchedEntityData}
 * metadata packets sent directly to each viewer.
 */
public final class PacketHologram extends Hologram {

    private @Nullable Display displayEntity;

    public PacketHologram(@NotNull HologramData data) {
        super(data);
    }

    @Override
    public int getEntityId() {
        return displayEntity != null ? displayEntity.getId() : -1;
    }

    @Override
    protected synchronized void create() {
        ServerLevel level = data.getLocation().getLevel();
        if (level == null) {
            return;
        }

        switch (data.getType()) {
            case TEXT -> this.displayEntity = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, level);
            case ITEM -> this.displayEntity = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
            case BLOCK -> this.displayEntity = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, level);
        }

        if (data instanceof DisplayHologramData dd && displayEntity != null) {
            displayEntity.setTransformationInterpolationDuration(dd.getInterpolationDuration());
            displayEntity.setTransformationInterpolationDelay(0);
        }

        update();
    }

    @Override
    protected synchronized void delete() {
        this.displayEntity = null;
        this.viewers.clear();
    }

    @Override
    protected synchronized void update() {
        if (displayEntity == null) {
            return;
        }

        HologramLocation location = data.getLocation();
        if (!location.isWorldLoaded()) {
            return;
        }

        displayEntity.setPos(location.x(), location.y(), location.z());
        displayEntity.setYRot(location.getYaw());
        displayEntity.setXRot(location.getPitch());

        if (displayEntity instanceof Display.TextDisplay textDisplay && data instanceof TextHologramData textData) {
            textDisplay.setLineWidth(Hologram.LINE_WIDTH);

            HologramColor background = textData.getBackground();
            if (background == null) {
                textDisplay.setBackgroundColor(Display.TextDisplay.INITIAL_BACKGROUND); // 0x40000000 = 1073741824
            } else if (background.equals(Hologram.TRANSPARENT)) {
                textDisplay.setBackgroundColor(0);
            } else {
                textDisplay.setBackgroundColor(background.asARGB());
            }

            byte flags = 0;
            if (textData.hasTextShadow()) {
                flags |= Display.TextDisplay.FLAG_SHADOW;
            }
            if (textData.isSeeThrough()) {
                flags |= Display.TextDisplay.FLAG_SEE_THROUGH;
            }
            switch (textData.getTextAlignment()) {
                case LEFT -> flags |= Display.TextDisplay.FLAG_ALIGN_LEFT;
                case RIGHT -> flags |= Display.TextDisplay.FLAG_ALIGN_RIGHT;
                case CENTER -> {
                    // neither left nor right flag set = centered
                }
            }
            textDisplay.setFlags(flags);
        } else if (displayEntity instanceof Display.ItemDisplay itemDisplay && data instanceof ItemHologramData itemData) {
            itemDisplay.setItemStack(itemData.getItemStack());
        } else if (displayEntity instanceof Display.BlockDisplay blockDisplay && data instanceof BlockHologramData blockData) {
            blockDisplay.setBlockState(blockData.getBlockState());
        }

        if (data instanceof DisplayHologramData displayData) {
            displayEntity.setBillboardConstraints(displayData.getBillboard());
            displayEntity.setBrightnessOverride(displayData.getBrightness());
            displayEntity.setTransformation(new Transformation(
                    displayData.getTranslation(),
                    new Quaternionf(),
                    displayData.getScale(),
                    new Quaternionf()
            ));
            displayEntity.setShadowRadius(displayData.getShadowRadius());
            displayEntity.setShadowStrength(displayData.getShadowStrength());
            displayEntity.setTransformationInterpolationDuration(displayData.getInterpolationDuration());

            // Vanilla viewRange is multiplied by 64 * viewDistanceScale on the client;
            // matching FancyHolograms' viewRange mapping ensures visibility up to visibilityDistance.
            displayEntity.setViewRange(Math.max(1.0f, displayData.getVisibilityDistance() / 16.0f));
        }
    }

    @Override
    protected synchronized boolean show(@NotNull ServerPlayer player) {
        if (player.connection == null) {
            return false;
        }
        if (!new HologramShowEvent(this, player).callEvent()) {
            return false;
        }

        if (this.displayEntity == null) {
            create();
        }
        if (this.displayEntity == null) {
            return false;
        }

        HologramLocation loc = data.getLocation();
        if (!loc.isSameWorld(player.level())) {
            return false;
        }

        ClientboundAddEntityPacket spawnPacket = new ClientboundAddEntityPacket(
                displayEntity.getId(),
                displayEntity.getUUID(),
                loc.x(),
                loc.y(),
                loc.z(),
                loc.getPitch(),
                loc.getYaw(),
                displayEntity.getType(),
                0,
                Vec3.ZERO,
                loc.getYaw()
        );
        player.connection.send(spawnPacket);

        this.viewers.add(player.getUUID());
        refresh(player);
        return true;
    }

    @Override
    protected synchronized boolean hide(@NotNull ServerPlayer player) {
        if (!new HologramHideEvent(this, player).callEvent()) {
            return false;
        }
        if (this.displayEntity == null) {
            this.viewers.remove(player.getUUID());
            return false;
        }

        if (player.connection != null) {
            player.connection.send(new ClientboundRemoveEntitiesPacket(displayEntity.getId()));
        }
        this.viewers.remove(player.getUUID());
        return true;
    }

    @Override
    protected synchronized void refresh(@NotNull ServerPlayer player) {
        if (this.displayEntity == null || player.connection == null) {
            return;
        }
        if (!isViewer(player)) {
            return;
        }

        HologramLocation loc = data.getLocation();

        PositionMoveRotation moveRot = new PositionMoveRotation(
                new Vec3(loc.x(), loc.y(), loc.z()),
                Vec3.ZERO,
                loc.getYaw(),
                loc.getPitch()
        );
        player.connection.send(new ClientboundTeleportEntityPacket(
                displayEntity.getId(),
                moveRot,
                Set.of(),
                false
        ));

        if (displayEntity instanceof Display.TextDisplay textDisplay) {
            Component text = getShownText(player);
            textDisplay.setText(text != null ? text : Component.empty());
        }

        List<SynchedEntityData.DataValue<?>> packed = packAllEntityData(displayEntity);
        if (!packed.isEmpty()) {
            player.connection.send(new ClientboundSetEntityDataPacket(displayEntity.getId(), packed));
        }
    }

    private static List<SynchedEntityData.DataValue<?>> packAllEntityData(@NotNull Display entity) {
        SynchedEntityData.DataItem<?>[] items = ((SynchedEntityDataAccessor) entity.getEntityData()).fh$getItemsById();
        List<SynchedEntityData.DataValue<?>> result = new ArrayList<>(items.length);
        for (SynchedEntityData.DataItem<?> item : items) {
            if (item != null) {
                result.add(item.value());
            }
        }
        return result;
    }
}
