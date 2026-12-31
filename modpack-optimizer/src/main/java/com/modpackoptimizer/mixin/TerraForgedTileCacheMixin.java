package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.RecentTiles;
import com.pandaismyname1.ultraterraforged.concurrent.cache.Cache;
import com.pandaismyname1.ultraterraforged.concurrent.cache.CacheManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.concurrent.TimeUnit;

/** See {@link RecentTiles}. */
@Mixin(targets = "com.pandaismyname1.ultraterraforged.world.worldgen.tile.TileCache", remap = false)
abstract class TerraForgedTileCacheMixin {
    @SuppressWarnings({"rawtypes", "unchecked"})
    @Redirect(method = "<init>", at = @At(value = "INVOKE", remap = false,
            target = "Lcom/pandaismyname1/ultraterraforged/concurrent/cache/CacheManager;createCache(IJJLjava/util/concurrent/TimeUnit;)Lcom/pandaismyname1/ultraterraforged/concurrent/cache/Cache;"))
    private Cache modpackoptimizer$fewerTiles(int capacity, long expireTime, long pollInterval, TimeUnit unit) {
        return CacheManager.createCache(Math.min(capacity, RecentTiles.limit()), expireTime, pollInterval, unit, RecentTiles::new);
    }
}
