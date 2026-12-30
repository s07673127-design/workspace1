package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.TreesLock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "tannyjung.tanshugetrees_core.Core$GlobalLocking", remap = false)
abstract class TansHugeTreesLockMixin {
    @Inject(method = "test()V", at = @At("HEAD"), cancellable = true, remap = false)
    private static void modpackoptimizer$test(CallbackInfo info) {
        TreesLock.await();
        info.cancel();
    }

    @Inject(method = "lock()V", at = @At("HEAD"), cancellable = true, remap = false)
    private static void modpackoptimizer$lock(CallbackInfo info) {
        TreesLock.lock();
        info.cancel();
    }

    @Inject(method = "unlock()V", at = @At("HEAD"), cancellable = true, remap = false)
    private static void modpackoptimizer$unlock(CallbackInfo info) {
        TreesLock.unlock();
        info.cancel();
    }
}
