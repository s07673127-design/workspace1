package com.mcatogether.client;

import com.mcatogether.McaTogether;
import com.mcatogether.Net;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.Map;

/** The round belly below the dress of a woman who is expecting a child. */
@Mod.EventBusSubscriber(modid = McaTogether.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class BellyLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private static final ResourceLocation LINEN = McaTogether.id("textures/entity/linen.png");
    private static final Map<Integer, Integer> PROGRESS = new HashMap<>();
    private static final int STEPS = 6;

    private BellyLayer(RenderLayerParent<T, M> parent) {
        super(parent);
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

    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void onLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            if ((Object) event.getSkin(skin) instanceof LivingEntityRenderer renderer) {
                renderer.addLayer(new BellyLayer(renderer));
            }
        }
        for (String name : new String[]{"female_villager", "male_villager"}) {
            EntityType type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("mca", name));
            if (type != null && (Object) event.getRenderer(type) instanceof LivingEntityRenderer renderer) {
                renderer.addLayer(new BellyLayer(renderer));
            }
        }
    }

    private static float size(LivingEntity who) {
        Integer progress = PROGRESS.get(who.getId());
        if (progress != null) {
            return 0.25F + 0.75F * progress / 100;
        }
        return who instanceof VillagerEntityMCA npc && npc.getRelationships().getPregnancy().isPregnant() ? 0.7F : 0;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T who, float walk, float speed, float partialTick, float age, float yaw, float pitch) {
        float size = size(who);
        if (size <= 0 || who.isInvisible() || !(getParentModel() instanceof HumanoidModel<?> model)) {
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
        if (who instanceof VillagerEntityMCA npc) {
            return npc.getClothes().isEmpty() ? null : ResourceLocation.tryParse(npc.getClothes());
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
