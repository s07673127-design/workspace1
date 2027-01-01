package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.Newcomers;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** See {@link Newcomers}. */
@Mixin(targets = "forge.net.conczin.mca.server.SpawnQueue", remap = false)
abstract class McaNewcomersMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/ConcurrentLinkedQueue;poll()Ljava/lang/Object;", remap = false), remap = false)
    private Object modpackoptimizer$whenReady(ConcurrentLinkedQueue<Object> queue) {
        return Newcomers.next(queue);
    }
}
