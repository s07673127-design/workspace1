package com.enderguardian.mixin;

import com.enderguardian.client.DragonCorpse;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.raiiiden.ragdollified.RagdollTransform;
import com.raiiiden.ragdollified.client.ClientRagdoll;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ragdollified draws the body of a dead dragon with the vanilla model. Here it gets the body she had while she lived. */
@Mixin(targets = "com.raiiiden.ragdollified.client.ClientRagdollRenderer", remap = false)
public abstract class RagdollRendererMixin {
    @Shadow
    private static RagdollTransform bodyTransform(ClientRagdoll ragdoll, int index) {
        throw new AssertionError();
    }

    @Inject(method = "renderEnderDragon", at = @At("HEAD"), cancellable = true, require = 0)
    private static void enderguardian$corpse(ClientRagdoll ragdoll, PoseStack stack, VertexConsumer buffer, int light, RagdollTransform torso, CallbackInfo info) {
        RagdollTransform[] bodies = new RagdollTransform[DragonCorpse.BODIES];
        for (int i = 0; i < bodies.length; i++) {
            bodies[i] = bodyTransform(ragdoll, i);
            if (bodies[i] == null) {
                return;
            }
        }
        DragonCorpse.render(bodies, stack, light);
        info.cancel();
    }
}
