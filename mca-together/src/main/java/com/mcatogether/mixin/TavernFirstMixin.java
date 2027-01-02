package com.mcatogether.mixin;

import com.mcatogether.Shop;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Every village that has room for it gets a tavern: it is tried first until one stands. */
@Mixin(StructureTemplatePool.class)
abstract class TavernFirstMixin {
    /** With this a new village (or whatever else) begins. */
    @Inject(method = {"getRandomTemplate", "m_227355_"}, at = @At("HEAD"), remap = false)
    private void mcatogether$begin(RandomSource random, CallbackInfoReturnable<StructurePoolElement> info) {
        Shop.begin();
    }

    @Inject(method = {"getShuffledTemplates", "m_227362_"}, at = @At("RETURN"), cancellable = true, remap = false)
    private void mcatogether$first(RandomSource random, CallbackInfoReturnable<List<StructurePoolElement>> info) {
        List<StructurePoolElement> sorted = Shop.tavernFirst(info.getReturnValue());
        if (sorted != info.getReturnValue()) {
            info.setReturnValue(sorted);
        }
    }
}
