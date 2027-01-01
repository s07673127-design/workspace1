package com.mcatogether.mixin;

import com.mcatogether.Scenes;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Two who sit back to back or dance must not be pushed apart, neither by each other nor by people who walk by. */
@Mixin(Entity.class)
abstract class PushMixin {
    @Inject(method = {"push(Lnet/minecraft/world/entity/Entity;)V", "m_7334_(Lnet/minecraft/world/entity/Entity;)V"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void mcatogether$stay(Entity other, CallbackInfo ci) {
        if (Scenes.stays((Entity) (Object) this) || Scenes.stays(other)) {
            ci.cancel();
        }
    }
}
