package com.modpackoptimizer.mixin;

import com.modpackoptimizer.Settings;
import com.modpackoptimizer.fix.SharedTerrain;
import com.pandaismyname1.ultraterraforged.world.worldgen.heightmap.Heightmap;
import com.pandaismyname1.ultraterraforged.world.worldgen.tile.Size;
import com.pandaismyname1.ultraterraforged.world.worldgen.tile.Tile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The body of one batch of a tile: see {@link SharedTerrain}. */
@Mixin(targets = "com.pandaismyname1.ultraterraforged.world.worldgen.tile.TileGenerator", remap = false)
abstract class TerraForgedTilesMixin {
    @Shadow(remap = false) private ThreadLocal<Heightmap> heightmap;
    @Shadow(remap = false) private int tileChunks;
    @Shadow(remap = false) private int tileBorder;
    @Shadow(remap = false) private Size tileSizeChunks;
    @Shadow(remap = false) private int batchSize;
    @Unique private final SharedTerrain modpackoptimizer$shared = new SharedTerrain(Settings.UTF_SHARED_CHUNKS);

    @Inject(method = "lambda$generate$2(IILcom/pandaismyname1/ultraterraforged/world/worldgen/tile/Tile;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void modpackoptimizer$fill(int chunkX, int chunkZ, Tile tile, CallbackInfo ci) {
        int total = tileSizeChunks.total();
        modpackoptimizer$shared.fill(tile, heightmap.get(), chunkX, chunkZ, Math.min(total, chunkX + batchSize),
                Math.min(total, chunkZ + batchSize), tileChunks, tileBorder);
        ci.cancel();
    }
}
