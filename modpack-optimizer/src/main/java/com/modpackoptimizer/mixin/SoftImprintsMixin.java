package com.modpackoptimizer.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * In first person the mod draws the player's hidden body a second time to learn the shape of the feet. Footprints are
 * made in ticks and accept a shape up to 40 ticks old, so once per tick is enough, and every fifth when standing still.
 */
@Mixin(targets = "com.nine.softimprints.core.contact.model.render.FirstPersonContactCapturer", remap = false)
abstract class SoftImprintsMixin {
    @Unique private static int modpackoptimizer$tick = -1;
    @Unique private static LocalPlayer modpackoptimizer$player;

    @Inject(method = "captureIfApplicable(F)V", at = @At("HEAD"), cancellable = true, remap = false)
    private static void modpackoptimizer$oncePerTick(float partialTick, CallbackInfo info) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        int since = player.tickCount - modpackoptimizer$tick;
        boolean still = player.getX() == player.xOld && player.getY() == player.yOld && player.getZ() == player.zOld
                && player.yBodyRot == player.yBodyRotO;
        if (player == modpackoptimizer$player && since >= 0 && since < (still ? 5 : 1)) {
            info.cancel();
            return;
        }
        modpackoptimizer$player = player;
        modpackoptimizer$tick = player.tickCount;
    }
}
