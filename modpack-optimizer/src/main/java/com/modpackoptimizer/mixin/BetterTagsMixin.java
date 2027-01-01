package com.modpackoptimizer.mixin;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * BetterNether and BetterEnd are loaded at the same time and fill the same tags of BCLib. The sets were not made for that:
 * now and then the game stopped at the start with "betterend has failed to load" (ConcurrentModificationException).
 */
@Mixin(targets = "org.betterx.worlds.together.tag.v3.TagRegistry", remap = false)
abstract class BetterTagsMixin {
    @Redirect(method = "getSetForTag", at = @At(value = "INVOKE", target = "Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"), remap = false)
    private Object modpackoptimizer$safeSet(Map<Object, Set<Object>> tags, Object tag, Function<Object, Set<Object>> ordinary) {
        return tags.computeIfAbsent(tag, key -> ConcurrentHashMap.newKeySet());
    }
}
