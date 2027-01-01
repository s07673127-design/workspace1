package com.mcatogether.mixin;

import com.mcatogether.client.Joints;
import net.minecraft.client.model.HumanoidModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clothes, hair and armour copy the pose of the figure below with this method; bent knees and elbows belong to it. */
@Mixin(HumanoidModel.class)
abstract class CopyMixin {
    @Inject(method = {"copyPropertiesTo(Lnet/minecraft/client/model/HumanoidModel;)V", "m_102872_(Lnet/minecraft/client/model/HumanoidModel;)V"}, at = @At("TAIL"), remap = false)
    private void mcatogether$joints(HumanoidModel<?> other, CallbackInfo ci) {
        Joints.copy((HumanoidModel<?>) (Object) this, other);
    }
}
