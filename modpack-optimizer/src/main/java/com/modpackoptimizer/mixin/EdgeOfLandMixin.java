package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.EdgeOfLand;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** See {@link EdgeOfLand}. */
@Mixin(value = ServerGamePacketListenerImpl.class)
abstract class EdgeOfLandMixin {
    @Inject(method = {"handleMovePlayer(Lnet/minecraft/network/protocol/game/ServerboundMovePlayerPacket;)V",
            "m_7185_(Lnet/minecraft/network/protocol/game/ServerboundMovePlayerPacket;)V"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void modpackoptimizer$walk(ServerboundMovePlayerPacket packet, CallbackInfo info) {
        ServerPlayer player = ((ServerGamePacketListenerImpl) (Object) this).player;
        if (packet.hasPosition() && EdgeOfLand.unfinished(player, packet.getX(player.getX()), packet.getZ(player.getZ()))) {
            EdgeOfLand.waiting((ServerGamePacketListenerImpl) (Object) this);
            info.cancel();
        }
    }

    @Inject(method = {"handleMoveVehicle(Lnet/minecraft/network/protocol/game/ServerboundMoveVehiclePacket;)V",
            "m_5659_(Lnet/minecraft/network/protocol/game/ServerboundMoveVehiclePacket;)V"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void modpackoptimizer$ride(ServerboundMoveVehiclePacket packet, CallbackInfo info) {
        if (EdgeOfLand.unfinished(((ServerGamePacketListenerImpl) (Object) this).player, packet.getX(), packet.getZ())) {
            EdgeOfLand.waiting((ServerGamePacketListenerImpl) (Object) this);
            info.cancel();
        }
    }
}
