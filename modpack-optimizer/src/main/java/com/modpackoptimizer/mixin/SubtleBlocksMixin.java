package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.BlockEffects;
import einstein.subtle_effects.util.BlockTickerProvider;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "einstein.subtle_effects.init.ModBlockTickers", remap = false)
abstract class SubtleBlocksMixin {
    @Shadow(remap = false) @Final @Mutable public static Map<Predicate<BlockState>, BlockTickerProvider> REGISTERED_SPECIAL;

    @Inject(method = "<clinit>", at = @At("TAIL"), remap = false)
    private static void modpackoptimizer$askOnce(CallbackInfo info) {
        REGISTERED_SPECIAL = new BlockEffects.Special(REGISTERED_SPECIAL);
    }
}
