package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.ModelLeftovers;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** See {@link ModelLeftovers}. */
@Mixin(value = ModelManager.class, remap = false)
abstract class ModelManagerMixin {
    @Inject(method = {"apply(Lnet/minecraft/client/resources/model/ModelManager$ReloadState;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
            "m_247616_(Lnet/minecraft/client/resources/model/ModelManager$ReloadState;Lnet/minecraft/util/profiling/ProfilerFiller;)V"}, at = @At("TAIL"), remap = false)
    private void modpackoptimizer$cleanUp(@Coerce Object state, ProfilerFiller profiler, CallbackInfo info) {
        ModelLeftovers.later(((ModelManager) (Object) this).getModelBakery());
    }
}
