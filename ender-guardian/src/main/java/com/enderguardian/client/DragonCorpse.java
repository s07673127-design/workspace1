package com.enderguardian.client;

import com.enderguardian.EnderGuardian;
import com.enderguardian.client.model.DragonModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.raiiiden.ragdollified.RagdollTransform;
import com.raiiiden.ragdollified.client.ClientDeathHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;

/** The dead boss with the mod Ragdollified, which moves ten bodies: torso, head, arms, wings, hind legs, neck and tail. */
@Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID, value = Dist.CLIENT)
public final class DragonCorpse {
    public static final int BODIES = 10;
    private static final String RAGDOLLS = "ragdollified";
    private static final float SCALE = 2.0F;
    private static DragonModel model;

    private DragonCorpse() {
    }

    /** A dragon dies in a way of her own that no death event reports to the client, so nothing would ever fall. */
    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent event) {
        if (event.getEntity() instanceof EnderDragon dragon && dragon.level().isClientSide && dragon.dragonDeathTime == 1 && ModList.get().isLoaded(RAGDOLLS)) {
            // Dragons look back over their shoulder: their direction is the opposite of what it is for every other mob.
            float direction = dragon.yBodyRot;
            dragon.yBodyRot = dragon.getYRot() + 180.0F;
            ClientDeathHandler.onLivingDeath(dragon, dragon.damageSources().generic());
            dragon.yBodyRot = direction;
        }
    }

    /** The stack already stands at the torso. */
    public static void render(RagdollTransform[] bodies, PoseStack stack, int light) {
        if (model == null) {
            model = new DragonModel(Minecraft.getInstance().getEntityModels().bakeLayer(DragonModel.LAYER));
        }
        Quaternionf torso = turn(bodies[0]);
        Quaternionf[] turns = new Quaternionf[BODIES];
        for (int i = 0; i < BODIES; i++) {
            Quaternionf own = new Quaternionf(torso).conjugate().mul(turn(bodies[i]));
            // The model is upside down compared with the bodies: half a turn around the length of the dragon.
            turns[i] = new Quaternionf(-own.x, -own.y, own.z, own.w);
        }
        model.corpse(turns);
        stack.pushPose();
        stack.mulPose(torso);
        stack.scale(-SCALE, -SCALE, SCALE);
        stack.translate(0.0F, DragonModel.CHEST_HEIGHT, 0.0F);
        model.render(stack, Minecraft.getInstance().renderBuffers().bufferSource().getBuffer(RenderType.entityCutoutNoCull(GuardianDragonRenderer.TEXTURE)), light,
                OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        stack.popPose();
    }

    private static Quaternionf turn(RagdollTransform body) {
        return new Quaternionf(body.rotation.x, body.rotation.y, body.rotation.z, body.rotation.w).normalize();
    }
}
