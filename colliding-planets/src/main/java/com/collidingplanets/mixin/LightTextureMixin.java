package com.collidingplanets.mixin;

import com.collidingplanets.client.SkyMood;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Lets the planets shine on the landscape. Only the colours of the light texture change, never a light level. */
@Mixin(LightTexture.class)
public abstract class LightTextureMixin {
    @ModifyArg(method = {"updateLightTexture(F)V", "m_109881_(F)V"}, index = 7, remap = false,
            at = @At(value = "INVOKE", remap = false,
                    target = "Lnet/minecraft/client/renderer/DimensionSpecialEffects;adjustLightmapColors(Lnet/minecraft/client/multiplayer/ClientLevel;FFFFIILorg/joml/Vector3f;)V"))
    private Vector3f collidingplanets$landscape(ClientLevel level, float partialTick, float skyDarken, float skyLight,
                                                float blockLight, int blockLevel, int skyLevel, Vector3f color) {
        SkyMood.landscape(color, skyLevel);
        return color;
    }
}
