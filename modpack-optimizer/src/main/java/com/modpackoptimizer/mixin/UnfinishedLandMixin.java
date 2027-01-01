package com.modpackoptimizer.mixin;

import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * "Give me the chunk, but do not load it" still waited until the chunk was finished when its generation had begun. Each
 * step of a player towards new land asks this for the collisions, so the server stood still until that land was there.
 * Now such land counts as not loaded, as it does a moment earlier. The player cannot enter it: the client does not have it yet.
 * After Canary, which replaces the method.
 */
@Mixin(value = ServerChunkCache.class, priority = 1500)
abstract class UnfinishedLandMixin {
    @Inject(method = {"getChunk(IILnet/minecraft/world/level/chunk/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;",
            "m_7587_(IILnet/minecraft/world/level/chunk/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;"},
            at = @At("HEAD"), cancellable = true, remap = false)
    private void modpackoptimizer$doNotWait(int x, int z, ChunkStatus status, boolean load, CallbackInfoReturnable<ChunkAccess> info) {
        ServerChunkCache self = (ServerChunkCache) (Object) this;
        if (!load && status == ChunkStatus.FULL && self.getLevel().getServer().isSameThread()) {
            info.setReturnValue(self.getChunkNow(x, z));
        }
    }
}
