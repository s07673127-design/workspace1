package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.SelectorAnswers;
import net.minecraft.commands.arguments.selector.options.EntitySelectorOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The test behind nbt= in a selector; its two names are those of the released game and of development. */
@Mixin(EntitySelectorOptions.class)
abstract class EntitySelectorMixin {
    @Inject(method = {"m_175173_", "lambda$bootStrap$49"}, at = @At("HEAD"), cancellable = true, remap = false)
    private static void modpackoptimizer$lookFirst(CompoundTag wanted, boolean negated, Entity entity, CallbackInfoReturnable<Boolean> info) {
        if (SelectorAnswers.differs(wanted, entity)) {
            info.setReturnValue(negated);
        }
    }
}
