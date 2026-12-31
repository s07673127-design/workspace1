package com.modpackoptimizer.mixin;

import java.util.ArrayList;
import java.util.List;
import net.minecraftforge.common.ForgeConfigSpec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Blur softens the world behind every window. A scene of Cinematic Interactions is a window too, but the world is its picture. */
@Mixin(targets = "com.tterrag.blur.Blur", remap = false)
abstract class BlurSceneMixin {
    @Redirect(
            method = "onScreenChange",
            at = @At(value = "INVOKE", target = "Lnet/minecraftforge/common/ForgeConfigSpec$ConfigValue;get()Ljava/lang/Object;"),
            remap = false)
    private static Object modpackoptimizer$leaveScenesSharp(ForgeConfigSpec.ConfigValue<?> exclusions) {
        Object value = exclusions.get();
        if (!(value instanceof List<?> names)) {
            return value;
        }
        List<Object> more = new ArrayList<>(names);
        more.add("dev.dyslexic.cinematic.");
        return more;
    }
}
