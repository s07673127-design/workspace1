package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.JeiGrindstone;
import net.minecraft.world.inventory.GrindstoneMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GrindstoneMenu.class)
public abstract class JeiGrindstoneMenuMixin {
    @Inject(method = {"createResult", "m_39593_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void modpackoptimizer$notYet(CallbackInfo info) {
        if (JeiGrindstone.quiet == (Object) this) {
            info.cancel();
        }
    }
}
