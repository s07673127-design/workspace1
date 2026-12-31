package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.RagdollModels;
import com.raiiiden.ragdollified.MobModelHelper;
import com.raiiiden.ragdollified.client.ClientRagdoll;
import net.minecraft.client.model.DrownedModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.IllagerModel;
import net.minecraft.client.model.SkeletonModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ragdollified copies the model of a resource pack when a mob dies, but uses the copy only for chickens and spiders.
 * Dead skeletons got thin vanilla limbs and the texture of the vanilla model, dead illagers lost their hoods and hats.
 */
@Mixin(targets = "com.raiiiden.ragdollified.client.ClientRagdollRenderer", remap = false)
abstract class RagdollMixin {
    @Unique private static final String OWNER = "Lcom/raiiiden/ragdollified/client/ClientRagdollRenderer;";
    @Shadow private static SkeletonModel<?> skeletonModel;
    @Shadow private static DrownedModel<?> drownedModel;
    @Shadow private static IllagerModel<?> illagerModel;
    @Shadow private static ModelPart witchRoot;
    @Unique private static ModelPart modpackoptimizer$witch;

    @Inject(method = "snapshotBaseRoot", at = @At("HEAD"), cancellable = true)
    private static void modpackoptimizer$accept(ClientRagdoll ragdoll, CallbackInfoReturnable<ModelPart> info) {
        ModelPart base = ragdoll.getModelType() == MobModelHelper.ModelType.WITCH ? witchRoot : RagdollModels.base(ragdoll);
        if (base != null) {
            info.setReturnValue(base);
        }
    }

    @Redirect(method = "renderMobModel", at = @At(value = "FIELD", target = OWNER + "skeletonModel:Lnet/minecraft/client/model/SkeletonModel;"))
    private static SkeletonModel<?> modpackoptimizer$skeleton(ClientRagdoll ragdoll) {
        return RagdollModels.of(ragdoll) instanceof SkeletonModel<?> model ? model : skeletonModel;
    }

    @Redirect(method = "renderMobModel", at = @At(value = "FIELD", target = OWNER + "drownedModel:Lnet/minecraft/client/model/DrownedModel;"))
    private static DrownedModel<?> modpackoptimizer$drowned(ClientRagdoll ragdoll) {
        return RagdollModels.of(ragdoll) instanceof DrownedModel<?> model ? model : drownedModel;
    }

    @Redirect(method = "renderIllager", at = @At(value = "FIELD", target = OWNER + "illagerModel:Lnet/minecraft/client/model/IllagerModel;"))
    private static IllagerModel<?> modpackoptimizer$illager(ClientRagdoll ragdoll) {
        return RagdollModels.of(ragdoll) instanceof IllagerModel<?> model ? model : illagerModel;
    }

    @Inject(method = "humanoidModelFor", at = @At("HEAD"), cancellable = true)
    private static void modpackoptimizer$zombie(ClientRagdoll ragdoll, CallbackInfoReturnable<HumanoidModel<?>> info) {
        if (RagdollModels.of(ragdoll) instanceof HumanoidModel<?> model) {
            info.setReturnValue(model);
        }
    }

    /** Hats and hair would count as a part of the head and move it. */
    @Inject(method = "setHeadPos", at = @At("HEAD"), cancellable = true)
    private static void modpackoptimizer$head(ModelPart head, CallbackInfo info) {
        float centre = RagdollModels.headCentre(head);
        if (centre > 0.0F) {
            head.setPos(0.0F, centre, 0.0F);
            info.cancel();
        }
    }

    /** The witch is drawn by a method that does not know whose body it draws. */
    @Inject(method = "getMobTexture", at = @At("RETURN"))
    private static void modpackoptimizer$remember(ClientRagdoll ragdoll, CallbackInfoReturnable<?> info) {
        var snapshot = ragdoll.getModelType() == MobModelHelper.ModelType.WITCH ? ragdoll.getModelSnapshot() : null;
        modpackoptimizer$witch = snapshot == null ? null : snapshot.root();
    }

    @Redirect(method = "renderWitch", at = @At(value = "FIELD", target = OWNER + "witchRoot:Lnet/minecraft/client/model/geom/ModelPart;"))
    private static ModelPart modpackoptimizer$witch() {
        return modpackoptimizer$witch == null ? witchRoot : modpackoptimizer$witch;
    }
}
