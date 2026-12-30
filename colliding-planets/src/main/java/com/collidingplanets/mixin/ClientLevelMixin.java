package com.collidingplanets.mixin;

import com.collidingplanets.client.SkyMood;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tints sky, clouds and stars. Both names of each method are listed, for development and for the released game. */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    @Inject(method = {"getSkyColor(Lnet/minecraft/world/phys/Vec3;F)Lnet/minecraft/world/phys/Vec3;", "m_171660_(Lnet/minecraft/world/phys/Vec3;F)Lnet/minecraft/world/phys/Vec3;"},
            at = @At("RETURN"), cancellable = true, remap = false)
    private void collidingplanets$sky(Vec3 position, float partialTick, CallbackInfoReturnable<Vec3> info) {
        info.setReturnValue(SkyMood.sky(info.getReturnValue()));
    }

    @Inject(method = {"getCloudColor(F)Lnet/minecraft/world/phys/Vec3;", "m_104808_(F)Lnet/minecraft/world/phys/Vec3;"},
            at = @At("RETURN"), cancellable = true, remap = false)
    private void collidingplanets$clouds(float partialTick, CallbackInfoReturnable<Vec3> info) {
        info.setReturnValue(SkyMood.clouds(info.getReturnValue()));
    }

    @Inject(method = {"getStarBrightness(F)F", "m_104811_(F)F"}, at = @At("RETURN"), cancellable = true, remap = false)
    private void collidingplanets$stars(float partialTick, CallbackInfoReturnable<Float> info) {
        info.setReturnValue(SkyMood.stars(info.getReturnValue()));
    }
}
