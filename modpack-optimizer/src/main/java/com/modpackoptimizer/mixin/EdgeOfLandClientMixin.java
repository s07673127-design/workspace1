package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.EdgeOfLandClient;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** See {@link EdgeOfLandClient}. */
@Mixin(Entity.class)
abstract class EdgeOfLandClientMixin {
    @ModifyVariable(method = {"move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V",
            "m_6478_(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"}, at = @At("HEAD"), argsOnly = true, remap = false)
    private Vec3 modpackoptimizer$stopAtTheEdge(Vec3 step) {
        Entity self = (Entity) (Object) this;
        return self.level().isClientSide ? EdgeOfLandClient.step(self, step) : step;
    }
}
