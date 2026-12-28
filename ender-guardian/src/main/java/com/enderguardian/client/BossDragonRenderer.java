package com.enderguardian.client;

import com.enderguardian.EnderGuardian;
import com.enderguardian.client.model.DragonModel;
import com.enderguardian.client.model.DragonPose;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EndCrystalRenderer;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.joml.Matrix4f;

/** The vanilla boss with the same body, always angry. Hit boxes and behaviour stay those of the vanilla dragon. */
final class BossDragonRenderer extends EntityRenderer<EnderDragon> {
    private static final float SCALE = 2.0F;
    private static final float DROP = 2.2F;
    private static final float DEATH_TIME = 200.0F;
    private static final ResourceLocation DISSOLVE = EnderGuardian.id("textures/entity/dragon_dissolve.png");

    private final DragonModel model;
    private final DragonPose pose = new DragonPose();

    BossDragonRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new DragonModel(context.bakeLayer(DragonModel.LAYER));
        shadowRadius = 0.5F;
    }

    @Override
    public void render(EnderDragon dragon, float yaw, float partialTick, PoseStack stack, MultiBufferSource buffers, int light) {
        fill(dragon, partialTick);
        model.setup(pose);
        int glow = GuardianDragonRenderer.shimmer(light);
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(-(float) dragon.getLatencyPos(7, partialTick)[0]));
        stack.translate(0.0F, -DROP * (1.0F - pose.ground * 0.8F), 0.0F);
        stack.scale(-SCALE, -SCALE, SCALE);
        boolean hurt = dragon.hurtTime > 0;
        if (dragon.dragonDeathTime > 0) {
            float gone = Math.max(0.02F, dragon.dragonDeathTime / DEATH_TIME);
            model.render(stack, buffers.getBuffer(RenderType.dragonExplosionAlpha(DISSOLVE)), glow, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, gone);
            model.render(stack, buffers.getBuffer(RenderType.entityDecal(GuardianDragonRenderer.TEXTURE)), glow, OverlayTexture.pack(0.0F, hurt), 1.0F,
                    1.0F, 1.0F, 1.0F);
        } else {
            model.render(stack, buffers.getBuffer(RenderType.entityCutoutNoCull(GuardianDragonRenderer.TEXTURE)), glow, OverlayTexture.pack(0.0F, hurt),
                    1.0F, 1.0F, 1.0F, 1.0F);
        }
        GuardianDragonRenderer.glow(model, stack, buffers, pose);
        stack.popPose();
        if (dragon.dragonDeathTime > 0) {
            rays(stack, buffers.getBuffer(RenderType.lightning()), (dragon.dragonDeathTime + partialTick) / DEATH_TIME);
        }
        if (dragon.nearestCrystal != null) {
            stack.pushPose();
            float x = (float) (dragon.nearestCrystal.getX() - Mth.lerp(partialTick, dragon.xo, dragon.getX()));
            float y = (float) (dragon.nearestCrystal.getY() - Mth.lerp(partialTick, dragon.yo, dragon.getY()));
            float z = (float) (dragon.nearestCrystal.getZ() - Mth.lerp(partialTick, dragon.zo, dragon.getZ()));
            EnderDragonRenderer.renderCrystalBeams(x, y + EndCrystalRenderer.getY(dragon.nearestCrystal, partialTick), z, partialTick, dragon.tickCount,
                    stack, buffers, light);
            stack.popPose();
        }
        super.render(dragon, yaw, partialTick, stack, buffers, light);
    }

    private void fill(EnderDragon dragon, float partialTick) {
        boolean sitting = dragon.getPhaseManager().getCurrentPhase().isSitting();
        float flap = Mth.lerp(partialTick, dragon.oFlapTime, dragon.flapTime) * Mth.TWO_PI;
        double[] now = dragon.getLatencyPos(0, partialTick);
        double[] body = dragon.getLatencyPos(5, partialTick);
        double[] behind = dragon.getLatencyPos(10, partialTick);
        pose.age = dragon.tickCount + partialTick;
        pose.ground = sitting ? 1.0F : 0.0F;
        pose.speed = sitting ? 0.0F : 0.8F;
        pose.climb = Mth.clamp((float) (now[1] - body[1]) * 0.3F, -1.0F, 1.0F);
        pose.pitch = Mth.clamp((float) (behind[1] - body[1]) * 0.17F, -0.7F, 0.7F);
        pose.roll = Mth.clamp(Mth.wrapDegrees((float) (body[0] - behind[0])) * 0.015F, -0.6F, 0.6F);
        pose.flap = flap;
        pose.angry = 1.0F;
        pose.roar = sitting && dragon.tickCount % 80 < 30 ? 1.0F : 0.0F;
        pose.mouth = VoicePlayer.mouth(dragon);
        for (int i = 0; i < pose.neckYaw.length; i++) {
            double[] ahead = dragon.getLatencyPos(5 - Math.min(5, i), partialTick);
            double[] before = dragon.getLatencyPos(6 - Math.min(5, i), partialTick);
            pose.neckYaw[i] = Mth.clamp(Mth.wrapDegrees((float) (ahead[0] - before[0])) * Mth.DEG_TO_RAD * 1.5F, -0.3F, 0.3F);
        }
        for (int i = 0; i < pose.tailYaw.length; i++) {
            double[] ahead = dragon.getLatencyPos(11 + i, partialTick);
            double[] after = dragon.getLatencyPos(12 + i, partialTick);
            pose.tailYaw[i] = Mth.clamp(Mth.wrapDegrees((float) (ahead[0] - after[0])) * Mth.DEG_TO_RAD * 1.5F, -0.35F, 0.35F);
            pose.tailPitch[i] = Mth.clamp((float) (after[1] - ahead[1]) * -0.10F, -0.2F, 0.2F);
        }
    }

    /** The light that breaks out of her while she dies, as in the original. */
    private static void rays(PoseStack stack, VertexConsumer buffer, float time) {
        float fade = Math.min(time > 0.8F ? (time - 0.8F) / 0.2F : 0.0F, 1.0F);
        int alpha = (int) (255.0F * (1.0F - fade));
        RandomSource random = RandomSource.create(432L);
        stack.pushPose();
        stack.translate(0.0F, 1.6F, 0.0F);
        for (int i = 0; i < (time + time * time) / 2.0F * 60.0F; i++) {
            stack.mulPose(Axis.XP.rotationDegrees(random.nextFloat() * 360.0F));
            stack.mulPose(Axis.YP.rotationDegrees(random.nextFloat() * 360.0F));
            stack.mulPose(Axis.ZP.rotationDegrees(random.nextFloat() * 360.0F + time * 90.0F));
            float length = random.nextFloat() * 20.0F + 5.0F + fade * 10.0F;
            float width = random.nextFloat() * 2.0F + 1.0F + fade * 2.0F;
            Matrix4f matrix = stack.last().pose();
            float side = 0.866F * width;
            float[][] rim = {{-side, length, -0.5F * width}, {side, length, -0.5F * width}, {0.0F, length, width}};
            for (int face = 0; face < 3; face++) {
                float[] from = rim[face];
                float[] to = rim[(face + 1) % 3];
                buffer.vertex(matrix, 0.0F, 0.0F, 0.0F).color(255, 255, 255, alpha).endVertex();
                buffer.vertex(matrix, from[0], from[1], from[2]).color(255, 0, 255, 0).endVertex();
                buffer.vertex(matrix, to[0], to[1], to[2]).color(255, 0, 255, 0).endVertex();
                buffer.vertex(matrix, 0.0F, 0.0F, 0.0F).color(255, 255, 255, alpha).endVertex();
            }
        }
        stack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(EnderDragon dragon) {
        return GuardianDragonRenderer.TEXTURE;
    }
}
