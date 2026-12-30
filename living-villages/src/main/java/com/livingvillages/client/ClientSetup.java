package com.livingvillages.client;

import com.livingvillages.LivingVillages;
import com.livingvillages.work.Pose;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Client side. MCA villagers have real arms and are drawn by MCA alone; only the fishing line is added to them. */
public final class ClientSetup {
    private static final ResourceLocation FLOAT = new ResourceLocation("textures/entity/fishing_hook.png");

    private ClientSetup() {
    }

    @Mod.EventBusSubscriber(modid = LivingVillages.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {
        }

        @SubscribeEvent
        public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
            event.registerLayerDefinition(WorkingArmsLayer.LOCATION, WorkingArmsLayer::create);
        }

        @SubscribeEvent
        public static void addLayers(EntityRenderersEvent.AddLayers event) {
            if (!(event.getRenderer(EntityType.VILLAGER) instanceof VillagerRenderer renderer)) {
                return;
            }
            var hand = event.getContext().getItemInHandRenderer();
            // The held item normally floats in front of the folded arms. While working it is in the hand instead.
            for (int i = 0; i < renderer.layers.size(); i++) {
                if (renderer.layers.get(i).getClass() == CrossedArmsItemLayer.class) {
                    renderer.layers.set(i, new CrossedArmsItemLayer<>(renderer, hand) {
                        @Override
                        public void render(PoseStack stack, MultiBufferSource buffers, int light, Villager villager, float walk, float amount,
                                float partial, float age, float yaw, float pitch) {
                            if (WorkPoses.get(villager) == null) {
                                super.render(stack, buffers, light, villager, walk, amount, partial, age, yaw, pitch);
                            }
                        }
                    });
                }
            }
            renderer.addLayer(new WorkingArmsLayer(renderer, event.getEntityModels().bakeLayer(WorkingArmsLayer.LOCATION), hand));
        }
    }

    @Mod.EventBusSubscriber(modid = LivingVillages.ID, value = Dist.CLIENT)
    public static final class GameEvents {
        private GameEvents() {
        }

        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent event) {
            if (event.phase == TickEvent.Phase.END && !Minecraft.getInstance().isPaused()) {
                WorkPoses.tick();
            }
        }

        @SubscribeEvent
        public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
            WorkPoses.clear();
        }

        @SubscribeEvent
        public static void beforeVillager(RenderLivingEvent.Pre<?, ?> event) {
            if (event.getEntity() instanceof Villager villager && event.getRenderer().getModel() instanceof VillagerModel<?> model
                    && model.root().hasChild("arms")) {
                model.root().getChild("arms").visible = WorkPoses.get(villager) == null || villager.isBaby();
            }
        }

        @SubscribeEvent
        public static void afterEntities(RenderLevelStageEvent event) {
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || WorkPoses.STATES.isEmpty()) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
            WorkPoses.STATES.int2ObjectEntrySet().forEach(e -> {
                if (e.getValue().pose == Pose.FISH && e.getValue().target != null && mc.level.getEntity(e.getIntKey()) instanceof Villager v) {
                    drawLine(event.getPoseStack(), buffers, event.getCamera().getPosition(), v, Vec3.atBottomCenterOf(e.getValue().target).add(0,
                            0.88 + Mth.sin((v.tickCount + event.getPartialTick()) * 0.12F) * 0.03, 0), event.getPartialTick(), mc);
                }
            });
            buffers.endBatch();
        }

        /** The float on the water and the line to the tip of the rod, as for a fishing player. */
        private static void drawLine(PoseStack stack, MultiBufferSource buffers, Vec3 camera, Villager v, Vec3 end, float partial, Minecraft mc) {
            if (end.distanceToSqr(camera) > 48.0 * 48.0) {
                return;
            }
            int light = LevelRenderer.getLightColor(mc.level, net.minecraft.core.BlockPos.containing(end.add(0, 0.3, 0)));
            stack.pushPose();
            stack.translate(end.x - camera.x, end.y - camera.y, end.z - camera.z);

            stack.pushPose();
            stack.scale(0.5F, 0.5F, 0.5F);
            stack.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
            stack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180.0F));
            Matrix4f m = stack.last().pose();
            Matrix3f n = stack.last().normal();
            VertexConsumer quad = buffers.getBuffer(RenderType.entityCutout(FLOAT));
            corner(quad, m, n, light, 0.0F, 0, 0, 1);
            corner(quad, m, n, light, 1.0F, 0, 1, 1);
            corner(quad, m, n, light, 1.0F, 1, 1, 0);
            corner(quad, m, n, light, 0.0F, 1, 0, 0);
            stack.popPose();

            double yaw = Math.toRadians(Mth.rotLerp(partial, v.yBodyRotO, v.yBodyRot));
            double side = v.getMainArm() == HumanoidArm.RIGHT ? 0.35 : -0.35;
            Vec3 tip = v.getPosition(partial).add(-Math.cos(yaw) * side - Math.sin(yaw) * 0.95, v.getBbHeight() * 0.93,
                    -Math.sin(yaw) * side + Math.cos(yaw) * 0.95).subtract(end);
            VertexConsumer line = buffers.getBuffer(RenderType.lineStrip());
            PoseStack.Pose last = stack.last();
            for (int i = 0; i <= 16; i++) {
                Vec3 a = onLine(tip, i / 16.0F);
                Vec3 b = onLine(tip, (i + 1) / 16.0F).subtract(a).normalize();
                line.vertex(last.pose(), (float) a.x, (float) a.y, (float) a.z).color(0, 0, 0, 255)
                        .normal(last.normal(), (float) b.x, (float) b.y, (float) b.z).endVertex();
            }
            stack.popPose();
        }

        private static Vec3 onLine(Vec3 tip, float t) {
            return new Vec3(tip.x * t, tip.y * (t * t + t) * 0.5 + 0.12, tip.z * t);
        }

        private static void corner(VertexConsumer buffer, Matrix4f m, Matrix3f n, int light, float x, int y, int u, int v) {
            buffer.vertex(m, x - 0.5F, y - 0.5F, 0.0F).color(255, 255, 255, 255).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                    .normal(n, 0.0F, 1.0F, 0.0F).endVertex();
        }
    }
}
