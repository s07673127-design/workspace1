package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.BiomeEffects;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "einstein.subtle_effects.ticking.BiomeEffectsManager", remap = false)
abstract class SubtleBiomeMixin {
    @Shadow(remap = false) @Final private static List<?> REGISTERED;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private static void modpackoptimizer$rollFirst(Level level, BlockPos pos, BlockState state, RandomSource random, CallbackInfo info) {
        double chance = BiomeEffects.greatest(REGISTERED, level.getGameTime());
        if (REGISTERED.isEmpty() || chance < 1.0 && random.nextDouble() >= chance) {
            info.cancel();
        } else {
            BiomeEffects.forget();
        }
    }

    @Redirect(method = "tick", remap = false, require = 1, at = @At(value = "INVOKE", ordinal = 0, remap = false,
            target = "Lnet/minecraft/util/RandomSource;m_188500_()D"))
    private static double modpackoptimizer$scaledRoll(RandomSource random) {
        return random.nextDouble() * BiomeEffects.current();
    }

    @Redirect(method = "tick", remap = false, at = @At(value = "INVOKE", ordinal = 0, remap = false,
            target = "Lnet/minecraft/world/level/Level;m_204166_(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;"))
    private static Holder<Biome> modpackoptimizer$sameBiome(Level level, BlockPos pos) {
        return BiomeEffects.biome(level, pos);
    }
}
