package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.RagdollModels;
import com.raiiiden.ragdollified.client.ClientModelSnapshots;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ragdollified has no copy of models of GeckoLib or of other mods: such mobs died in the vanilla model with a texture that does not belong to it. */
@Mixin(targets = "com.raiiiden.ragdollified.client.ClientModelSnapshots", remap = false)
abstract class RagdollSnapshotMixin {
    @Inject(method = "forEntity", at = @At("RETURN"), cancellable = true)
    private static void modpackoptimizer$improve(int id, CallbackInfoReturnable<ClientModelSnapshots.Snapshot> info) {
        info.setReturnValue(RagdollModels.improve(id, info.getReturnValue()));
    }
}
