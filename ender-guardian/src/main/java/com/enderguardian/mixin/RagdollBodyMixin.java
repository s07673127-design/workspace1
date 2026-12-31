package com.enderguardian.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** The dead dragon stayed on her feet, because her legs are stiff columns. With short ones, folded under her, she lies on her belly. */
@Mixin(targets = "com.raiiiden.ragdollified.RagdollBodyFactory", remap = false)
public abstract class RagdollBodyMixin {
    @ModifyConstant(method = "buildEnderDragon", constant = {@Constant(floatValue = 1.59375F), @Constant(floatValue = 2.28125F)}, require = 0)
    private static float enderguardian$legs(float halfLength) {
        return 0.4F;
    }

    @ModifyConstant(method = "buildEnderDragon", constant = {@Constant(floatValue = -1.78125F, ordinal = 0), @Constant(floatValue = -1.78125F, ordinal = 2), @Constant(floatValue = -2.21875F)}, require = 0)
    private static float enderguardian$height(float height) {
        return -0.5F;
    }
}
