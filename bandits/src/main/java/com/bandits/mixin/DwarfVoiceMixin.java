package com.bandits.mixin;

import com.bandits.Bandits;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** getAmbientSound, getHurtSound and getDeathSound under their names in the released game. */
@Mixin(targets = {
        "net.nyra.dwarfstyranny.entity.SkeletonDwarfVillagerEntity",
        "net.nyra.dwarfstyranny.entity.SkeletonDwarfGuardEntity",
        "net.nyra.dwarfstyranny.entity.SkeletonDwarfBlacksmithEntity",
        "net.nyra.dwarfstyranny.entity.SkeletonDwarfInnkeeperEntity",
        "net.nyra.dwarfstyranny.entity.SkeletonDwarfJewelerEntity",
        "net.nyra.dwarfstyranny.entity.SkeletonDwarfKingEntity"
}, remap = false)
abstract class DwarfVoiceMixin {
    @Inject(method = "m_7515_()Lnet/minecraft/sounds/SoundEvent;", at = @At("HEAD"), cancellable = true, remap = false)
    private void bandits$ambient(CallbackInfoReturnable<SoundEvent> result) {
        result.setReturnValue(Bandits.DWARF_AMBIENT.get());
    }

    @Inject(method = "m_7975_(Lnet/minecraft/world/damagesource/DamageSource;)Lnet/minecraft/sounds/SoundEvent;", at = @At("HEAD"), cancellable = true, remap = false)
    private void bandits$hurt(DamageSource source, CallbackInfoReturnable<SoundEvent> result) {
        result.setReturnValue(Bandits.DWARF_HURT.get());
    }

    @Inject(method = "m_5592_()Lnet/minecraft/sounds/SoundEvent;", at = @At("HEAD"), cancellable = true, remap = false)
    private void bandits$death(CallbackInfoReturnable<SoundEvent> result) {
        result.setReturnValue(Bandits.DWARF_DEATH.get());
    }
}
