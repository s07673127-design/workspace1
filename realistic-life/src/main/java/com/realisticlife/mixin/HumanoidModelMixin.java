package com.realisticlife.mixin;

import com.realisticlife.client.Joints;
import net.minecraft.client.model.HumanoidModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Layers copy the pose of the figure below them with this method; bent knees and elbows belong to the pose. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Inject(method = {"copyPropertiesTo(Lnet/minecraft/client/model/HumanoidModel;)V",
            "m_102872_(Lnet/minecraft/client/model/HumanoidModel;)V"}, at = @At("TAIL"), remap = false)
    private void realisticlife$copyJoints(HumanoidModel<?> other, CallbackInfo info) {
        Joints.copy((HumanoidModel<?>) (Object) this, other);
    }
}
