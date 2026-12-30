package com.modpackoptimizer.mixin;

import com.modpackoptimizer.Settings;
import com.modpackoptimizer.fix.PlayerChecks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import toughasnails.api.temperature.TemperatureHelper;
import toughasnails.api.temperature.TemperatureLevel;

/** The temperature of a place was worked out from hundreds of blocks in every tick; it changes far more slowly. */
@Mixin(targets = "toughasnails.temperature.TemperatureHandler", remap = false)
abstract class ToughAsNailsPlayerMixin {
    @Unique private static final PlayerChecks<TemperatureLevel> modpackoptimizer$checks = new PlayerChecks<>(Settings.TAN_TICKS);

    @Redirect(method = "onPlayerTick", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Ltoughasnails/api/temperature/TemperatureHelper;getTemperatureAtPos(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Ltoughasnails/api/temperature/TemperatureLevel;"))
    private static TemperatureLevel modpackoptimizer$remember(Level level, BlockPos pos, Player player) {
        return modpackoptimizer$checks.get(player, pos, () -> TemperatureHelper.getTemperatureAtPos(level, pos));
    }
}
