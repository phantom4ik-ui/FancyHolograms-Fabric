package de.oliver.fancyholograms.mixin;

import de.oliver.fancyholograms.FancyHolograms;
import de.oliver.fancyholograms.listeners.HologramListeners;
import net.minecraft.network.protocol.common.ServerboundClientInformationPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Objects;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerMixin {

    @Shadow
    public ServerPlayer player;

    @Inject(method = "handleAcceptPlayerLoad", at = @At("TAIL"))
    private void fh$onPlayerClientLoaded(ServerboundPlayerLoadedPacket packet, CallbackInfo ci) {
        if (FancyHolograms.canGet() && this.player != null) {
            HologramListeners.onPlayerClientLoaded(this.player);
        }
    }

    @Inject(method = "handleClientInformation", at = @At("HEAD"))
    private void fh$onClientInformation(ServerboundClientInformationPacket packet, CallbackInfo ci) {
        if (!FancyHolograms.canGet() || this.player == null) {
            return;
        }
        String oldLang = this.player.clientInformation() != null ? this.player.clientInformation().language() : null;
        String newLang = packet.information() != null ? packet.information().language() : null;
        if (!Objects.equals(oldLang, newLang)) {
            HologramListeners.onPlayerLocaleChanged(this.player);
        }
    }
}
