package com.mcatogether.mixin;

import com.mcatogether.Family;
import forge.net.conczin.mca.entity.VillagerEntityMCA;
import forge.net.conczin.mca.entity.ai.Pregnancy;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MCA puts the baby into the inventory at once; here it takes its time. */
@Mixin(value = Pregnancy.class, remap = false)
abstract class FamilyMixin {
    @Shadow
    @Final
    private VillagerEntityMCA mother;

    @Inject(method = "procreate", at = @At("HEAD"), cancellable = true, remap = false)
    private void mcatogether$wait(Entity spouse, CallbackInfo ci) {
        if (Family.expect(mother, spouse)) {
            ci.cancel();
        }
    }
}
