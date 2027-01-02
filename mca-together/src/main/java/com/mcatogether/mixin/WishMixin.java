package com.mcatogether.mixin;

import com.mcatogether.Family;
import forge.net.conczin.mca.entity.VillagerEntityMCA;
import forge.net.conczin.mca.entity.interaction.EntityCommandHandler;
import forge.net.conczin.mca.entity.interaction.VillagerCommandHandler;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only adults, and nobody twice at a time. */
@Mixin(value = VillagerCommandHandler.class, remap = false)
abstract class WishMixin extends EntityCommandHandler<VillagerEntityMCA> {
    private WishMixin(VillagerEntityMCA entity) {
        super(entity);
    }

    @Inject(method = "handle", at = @At("HEAD"), cancellable = true, remap = false)
    private void mcatogether$notNow(ServerPlayer player, String command, CallbackInfoReturnable<Boolean> cir) {
        if (command.equals("procreate") && Family.refuses(entity, player)) {
            cir.setReturnValue(true);
        }
    }
}
