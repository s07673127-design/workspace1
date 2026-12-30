package com.modpackoptimizer.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * After a successful download the mod deletes the very file it has just written. Windows refuses, because the file is
 * still open, and all is well; on Linux and macOS the tree pack is gone and no huge tree ever grows.
 */
@Mixin(targets = "tannyjung.tanshugetrees_core.outside.OutsideUtils", remap = false)
abstract class TansHugeTreesDownloadMixin {
    @Redirect(method = "download", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Ltannyjung/tanshugetrees_core/outside/FileManager;delete(Ljava/lang/String;)V"))
    private static void modpackoptimizer$keepDownload(String path) {}
}
