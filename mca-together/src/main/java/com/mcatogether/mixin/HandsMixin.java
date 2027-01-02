package com.mcatogether.mixin;

import com.mcatogether.Family;
import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MCA clears the hands of its villagers again and again. Nobody takes a baby away like that. */
@Mixin(Mob.class)
abstract class HandsMixin {
    @Inject(method = {"setItemSlot(Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/world/item/ItemStack;)V",
            "m_8061_(Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/world/item/ItemStack;)V"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void mcatogether$hold(EquipmentSlot slot, ItemStack stack, CallbackInfo ci) {
        if (slot == EquipmentSlot.MAINHAND && (Object) this instanceof VillagerEntityMCA npc && !npc.level().isClientSide && Family.keepsHands(npc, stack)) {
            ci.cancel();
        }
    }
}
