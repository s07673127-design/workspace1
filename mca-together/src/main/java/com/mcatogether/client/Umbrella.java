package com.mcatogether.client;

import com.mcatogether.Act;
import com.mcatogether.McaTogether;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** A red umbrella over two people who walk side by side. */
final class Umbrella {
    private static final ResourceLocation TEXTURE = McaTogether.id("textures/entity/umbrella.png");
    private static final int PANELS = 8;
    private static final float WIDE = 1.05F;
    private static final float TOP = 2.55F;
    private static final float EDGE = 2.2F;

    private Umbrella() {
    }

    static void draw(VillagerEntityMCA npc, PoseStack pose, MultiBufferSource buffers, int light, float partialTick) {
        Stage.Role role = Stage.of(npc);
        if (role == null || role.act() != Act.UMBRELLA || npc.isInvisible()) {
            return;
        }
        float open = role.blend(partialTick);
        float scale = Stage.scale(npc);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partialTick, npc.yBodyRotO, npc.yBodyRot)));
        // To the left of the partner, a little ahead: where their hand is.
        pose.translate(0.36 * scale, 0, 0.3 * scale);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        float wide = WIDE * open;
        for (int i = 0; i < PANELS; i++) {
            float a = Mth.TWO_PI * i / PANELS;
            float b = Mth.TWO_PI * (i + 1) / PANELS;
            float u = i % 2 * 0.5F;
            float middle = TOP - (TOP - EDGE) * 0.35F;
            float in = wide * 0.55F;
            quad(buffer, pose.last(), light, 0, TOP, 0, 0, TOP, 0, Mth.cos(b) * in, middle, Mth.sin(b) * in, Mth.cos(a) * in, middle, Mth.sin(a) * in, u, 0, u + 0.5F, 0.4F);
            quad(buffer, pose.last(), light, Mth.cos(a) * in, middle, Mth.sin(a) * in, Mth.cos(b) * in, middle, Mth.sin(b) * in,
                    Mth.cos(b) * wide, EDGE, Mth.sin(b) * wide, Mth.cos(a) * wide, EDGE, Mth.sin(a) * wide, u, 0.4F, u + 0.5F, 0.75F);
        }
        float r = 0.025F;
        float low = 1.0F * scale;
        for (int i = 0; i < 4; i++) {
            float a = Mth.HALF_PI * i + Mth.PI / 4;
            float b = a + Mth.HALF_PI;
            quad(buffer, pose.last(), light, Mth.cos(a) * r, TOP + 0.1F, Mth.sin(a) * r, Mth.cos(b) * r, TOP + 0.1F, Mth.sin(b) * r,
                    Mth.cos(b) * r, low, Mth.sin(b) * r, Mth.cos(a) * r, low, Mth.sin(a) * r, 0, 0.8F, 1, 1);
        }
        pose.popPose();
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose, int light, float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3, float u0, float v0, float u1, float v1) {
        float[][] corners = {{x0, y0, z0, u0, v0}, {x1, y1, z1, u1, v0}, {x2, y2, z2, u1, v1}, {x3, y3, z3, u0, v1}};
        for (float[] c : corners) {
            buffer.vertex(pose.pose(), c[0], c[1], c[2]).color(255, 255, 255, 255).uv(c[3], c[4]).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(light).normal(pose.normal(), 0, 1, 0).endVertex();
        }
    }
}
