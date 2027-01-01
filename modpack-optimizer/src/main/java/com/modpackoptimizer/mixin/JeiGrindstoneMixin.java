package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.JeiGrindstone;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** JEI lays two items into a grindstone of its own and then asks for the result; each item laid asked twice already. */
@Pseudo
@Mixin(targets = "mezz.jei.forge.platform.RecipeHelper", remap = false)
public abstract class JeiGrindstoneMixin {
    @Inject(method = "getGrindstoneResult", at = @At("HEAD"), remap = false)
    private void modpackoptimizer$layQuietly(GrindstoneMenu menu, ItemStack top, ItemStack bottom, CallbackInfoReturnable<ItemStack> result) {
        JeiGrindstone.quiet = menu;
    }

    @Inject(method = "getGrindstoneResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/GrindstoneMenu;m_39593_()V"), remap = false)
    private void modpackoptimizer$askOnce(GrindstoneMenu menu, ItemStack top, ItemStack bottom, CallbackInfoReturnable<ItemStack> result) {
        JeiGrindstone.quiet = null;
    }
}
