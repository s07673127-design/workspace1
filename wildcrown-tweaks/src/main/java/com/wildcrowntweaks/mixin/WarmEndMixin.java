package com.wildcrowntweaks.mixin;

import com.wildcrowntweaks.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraftforge.eventbus.api.Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * KeepItHealthy makes the temperature of a player out of biome and light. The End is always dark, so everybody caught a deadly cold there. Now it
 * counts as a plain at noon. The names are getBaseTemperature and getMaxLocalRawBrightness in the released game.
 */
@Mixin(targets = "com.simpfey.kih.procedures.OnPlayerTickUpdateProcedure", remap = false)
abstract class WarmEndMixin {
    private static final String TICK =
            "execute(Lnet/minecraftforge/eventbus/api/Event;Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V";

    @Redirect(method = TICK, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;m_47554_()F"), require = 0, remap = false)
    private static float wildcrowntweaks$warmth(Biome biome, Event event, LevelAccessor world, double x, double y, double z, Entity entity) {
        return wildcrowntweaks$warm(world) ? 0.8F : biome.getBaseTemperature();
    }

    @Redirect(method = TICK, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/LevelAccessor;m_46803_(Lnet/minecraft/core/BlockPos;)I"),
            require = 0, remap = false)
    private static int wildcrowntweaks$light(LevelAccessor level, BlockPos pos, Event event, LevelAccessor world, double x, double y, double z, Entity entity) {
        return wildcrowntweaks$warm(world) ? 15 : level.getMaxLocalRawBrightness(pos);
    }

    private static boolean wildcrowntweaks$warm(LevelAccessor world) {
        return world instanceof Level level && level.dimension() == Level.END && Config.END_WARM.get();
    }
}
