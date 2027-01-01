package com.bandits.mixin;

import com.bandits.client.Looks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** m_5478_ is getTextureLocation under its name in the released game. */
@Mixin(targets = {
        "net.nyra.dwarfstyranny.client.renderer.SkeletonDwarfVillagerRenderer",
        "net.nyra.dwarfstyranny.client.renderer.SkeletonDwarfGuardRenderer",
        "net.nyra.dwarfstyranny.client.renderer.SkeletonDwarfBlacksmithRenderer",
        "net.nyra.dwarfstyranny.client.renderer.SkeletonDwarfInnkeeperRenderer",
        "net.nyra.dwarfstyranny.client.renderer.SkeletonDwarfJewelerRenderer",
        "net.nyra.dwarfstyranny.client.renderer.SkeletonDwarfKingRenderer",
        "net.orcinus.galosphere.client.renderer.entity.PreservedRenderer",
        "org.betterx.betternether.entity.render.RenderJungleSkeleton",
        "ydmsama.hundred_years_war.client.renderer.HywSkeletonRenderer",
        "ydmsama.hundred_years_war.client.renderer.HywSkeletonMageRenderer",
        "ydmsama.hundred_years_war.client.renderer.HywWitherSkeletonMageRenderer",
        "ydmsama.hundred_years_war.client.renderer.HywWitherSkeletonRenderer",
        "ydmsama.hundred_years_war.client.renderer.SkeletonMountedArcherRenderer",
        "ydmsama.hundred_years_war.client.renderer.mounted.SkeletonLightCavalryRenderer"
}, remap = false)
abstract class LooksMixin {
    @Inject(method = "m_5478_(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/resources/ResourceLocation;", at = @At("RETURN"), cancellable = true, remap = false)
    private void bandits$look(Entity entity, CallbackInfoReturnable<ResourceLocation> result) {
        result.setReturnValue(Looks.of(entity, result.getReturnValue()));
    }
}
