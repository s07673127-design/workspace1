package com.mcatogether.client;

import com.mcatogether.McaTogether;
import com.mcatogether.Net;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;

/** The round belly below the dress of a woman who is expecting a child. */
public final class Belly {
    private static final ResourceLocation LINEN = McaTogether.id("textures/entity/linen.png");
    private static final Map<Integer, Integer> PROGRESS = new HashMap<>();
    private static final int STEPS = 6;

    private Belly() {
    }

    public static void put(Net.Belly belly) {
        if (belly.progress() < 0) {
            PROGRESS.remove(belly.who());
        } else {
            PROGRESS.put(belly.who(), belly.progress());
        }
    }

    static void clear() {
        PROGRESS.clear();
    }

    private static float size(LivingEntity who) {
        Integer progress = PROGRESS.get(who.getId());
        if (progress != null) {
            return 0.25F + 0.75F * progress / 100;
        }
        return who instanceof VillagerEntityMCA npc && npc.getRelationships().getPregnancy().isPregnant() ? 0.7F : 0;
    }

    /** Villagers of MCA have no place for more layers, so this is called when their pose is ready. */
    public static void draw(HumanoidModel<?> model, LivingEntity who, PoseStack pose, MultiBufferSource buffers, int light) {
        float size = size(who);
        if (size <= 0 || who.isInvisible()) {
            return;
        }
        pose.pushPose();
        model.body.translateAndRotate(pose);
        // First linen, so that there is cloth everywhere, then the front of what they wear.
        dome(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(LINEN)), light, size, 0, 0, 1, 1, 0);
        ResourceLocation dress = dress(who);
        if (dress != null) {
            dome(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(dress)), light, size, 20 / 64F, 24 / 64F, 28 / 64F, 32 / 64F, 0.004F);
        }
        pose.popPose();
    }

    private static ResourceLocation dress(LivingEntity who) {
        ResourceLocation wear = Wear.of(who);
        if (wear != null) {
            return wear;
        }
        if (who instanceof VillagerEntityMCA npc) {
            return npc.getClothes().isEmpty() || npc.getClothes().startsWith("immersive_library") ? null : ResourceLocation.tryParse(npc.getClothes());
        }
        return who instanceof Player && who instanceof net.minecraft.client.player.AbstractClientPlayer player ? player.getSkinTextureLocation() : null;
    }

    /** Half an egg on the lower front of the body, in the same blocky steps as everything else. */
    private static void dome(PoseStack pose, VertexConsumer buffer, int light, float size, float u0, float v0, float u1, float v1, float out) {
        for (int x = 0; x < STEPS; x++) {
            for (int y = 0; y < STEPS; y++) {
                float[][] corners = {{x, y}, {x + 1, y}, {x + 1, y + 1}, {x, y + 1}};
                for (float[] corner : corners) {
                    float a = corner[0] / STEPS;
                    float b = corner[1] / STEPS;
                    float h = bulge(a, b);
                    float px = (a - 0.5F) * 0.46F;
                    float py = 0.28F + b * 0.46F;
                    float pz = -0.122F - h * 0.3F * size - out;
                    float nx = bulge(a - 0.05F, b) - bulge(a + 0.05F, b);
                    float ny = bulge(a, b - 0.05F) - bulge(a, b + 0.05F);
                    float length = Mth.sqrt(nx * nx + ny * ny + 0.04F);
                    buffer.vertex(pose.last().pose(), px, py, pz).color(255, 255, 255, 255).uv(Mth.lerp(a, u0, u1), Mth.lerp(b, v0, v1))
                            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.last().normal(), -nx / length, -ny / length, -0.2F / length).endVertex();
                }
            }
        }
    }

    private static float bulge(float a, float b) {
        float x = 2 * a - 1;
        float y = 2 * (b - 0.08F) / 0.92F - 1;
        return Mth.sqrt(Math.max(0, 1 - x * x)) * Mth.sqrt(Math.max(0, 1 - y * y));
    }
}
