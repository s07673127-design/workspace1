package com.mcatogether.mixin;

import com.mcatogether.Bandit;
import forge.net.conczin.mca.entity.ZombieVillagerEntityMCA;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.ZombieVillager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The sounds of zombies, which the mod Bandits replaces with voices. Each method under its names of development and of the game. */
@Mixin(value = ZombieVillager.class, remap = false)
abstract class ZombieVoiceMixin {
    private boolean mcatogether$isBandit() {
        return Bandit.THERE && (Object) this instanceof ZombieVillagerEntityMCA;
    }

    @Inject(method = {"getAmbientSound()Lnet/minecraft/sounds/SoundEvent;", "m_7515_()Lnet/minecraft/sounds/SoundEvent;"}, at = @At("HEAD"), cancellable = true)
    private void mcatogether$ambient(CallbackInfoReturnable<SoundEvent> info) {
        if (mcatogether$isBandit()) {
            info.setReturnValue(SoundEvents.ZOMBIE_AMBIENT);
        }
    }

    @Inject(method = {"getHurtSound(Lnet/minecraft/world/damagesource/DamageSource;)Lnet/minecraft/sounds/SoundEvent;",
            "m_7975_(Lnet/minecraft/world/damagesource/DamageSource;)Lnet/minecraft/sounds/SoundEvent;"}, at = @At("HEAD"), cancellable = true)
    private void mcatogether$hurt(DamageSource source, CallbackInfoReturnable<SoundEvent> info) {
        if (mcatogether$isBandit()) {
            info.setReturnValue(SoundEvents.ZOMBIE_HURT);
        }
    }

    @Inject(method = {"getDeathSound()Lnet/minecraft/sounds/SoundEvent;", "m_5592_()Lnet/minecraft/sounds/SoundEvent;"}, at = @At("HEAD"), cancellable = true)
    private void mcatogether$death(CallbackInfoReturnable<SoundEvent> info) {
        if (mcatogether$isBandit()) {
            info.setReturnValue(SoundEvents.ZOMBIE_DEATH);
        }
    }
}
