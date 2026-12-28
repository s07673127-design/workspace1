package com.enderguardian.mixin;

import com.enderguardian.world.DragonManager;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets the vanilla fight rest while the dragon is a character. During a war nothing is changed. Every method is listed
 * with its readable name for development and with the name of the released game.
 */
@Mixin(EndDragonFight.class)
public abstract class EndDragonFightMixin {
    @Inject(method = {"tick()V", "m_64095_()V"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void enderguardian$rest(CallbackInfo info) {
        if (DragonManager.restFight((EndDragonFight) (Object) this)) {
            info.cancel();
        }
    }

    @Inject(method = {"tryRespawn()V", "m_64100_()V"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void enderguardian$noRitualWhileAlive(CallbackInfo info) {
        if (DragonManager.isCalm(((EndDragonFight) (Object) this).level)) {
            info.cancel();
        }
    }

    @Inject(method = {"setDragonKilled(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;)V",
            "m_64085_(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;)V"}, at = @At("TAIL"), remap = false)
    private void enderguardian$slain(EnderDragon dragon, CallbackInfo info) {
        DragonManager.onSlain((EndDragonFight) (Object) this);
    }
}
