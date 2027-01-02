package com.mcatogether.mixin;

import com.mcatogether.Shop;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** A village needs one cloth shop, not five. */
@Mixin(StructureStart.class)
abstract class OneShopMixin {
    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true, remap = false)
    private static PiecesContainer mcatogether$oneShop(PiecesContainer pieces) {
        return Shop.onlyOne(pieces);
    }
}
