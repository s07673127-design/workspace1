package com.mcatogether.mixin;

import com.mcatogether.client.SceneCamera;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A method that Forge adds: called after every mod had its say about the view, just before it is used. */
@Mixin(value = Camera.class, remap = false)
abstract class CameraMixin {
    @Inject(method = "setAnglesInternal(FF)V", at = @At("TAIL"))
    private void mcatogether$scene(float yaw, float pitch, CallbackInfo info) {
        SceneCamera.view((Camera) (Object) this, yaw, pitch);
    }
}
