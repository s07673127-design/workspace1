package com.mcatogether.client;

import com.mcatogether.Act;
import com.mcatogether.McaTogether;
import com.mcatogether.Stream;
import com.mcatogether.Toilet;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** Draws the stream of villagers in the same way as Realistic Life draws that of the players. */
@Mod.EventBusSubscriber(modid = McaTogether.ID, value = Dist.CLIENT)
final class StreamView {
    private static final RenderType STREAM = RenderType.entityTranslucent(McaTogether.id("textures/entity/stream.png"));
    private static final double VISIBLE = 48;

    private StreamView() {
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || minecraft.level == null || !Stage.isPeeing()) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        var buffers = minecraft.renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        for (Stage.Role role : Stage.all()) {
            if (role.act() != Act.PEE || role.isOver() || Toilet.how(role.show.detail()) == Toilet.ON_TOILET
                    || !(minecraft.level.getEntity(role.show.npc()) instanceof VillagerEntityMCA npc) || npc.isInvisible()
                    || npc.distanceToSqr(camera) > VISIBLE * VISIBLE) {
                continue;
            }
            float age = role.age(event.getPartialTick());
            float strength = Stream.strength(age, role.show.ticks());
            if (strength <= 0) {
                continue;
            }
            pose.pushPose();
            pose.translate(-camera.x, -camera.y, -camera.z);
            draw(npc, role, age, strength, event.getPartialTick(), pose, buffers.getBuffer(STREAM));
            pose.popPose();
        }
        buffers.endBatch(STREAM);
    }

    private static void draw(VillagerEntityMCA npc, Stage.Role role, float age, float strength, float partialTick, PoseStack pose, VertexConsumer buffer) {
        List<Vec3> points = Stream.trace(npc, npc.getPosition(partialTick), role.show.npcYaw(), Toilet.how(role.show.detail()) == Toilet.STANDS,
                Poses.drop(role, partialTick), strength, npc.getRawScaleFactor()).points();
        int segments = points.size() - 1;
        for (int i = 0; i < segments; i++) {
            float from = i / (float) segments;
            float to = (i + 1) / (float) segments;
            Vec3 a = wobble(points.get(i), from, age);
            Vec3 b = wobble(points.get(i + 1), to, age);
            int light = LevelRenderer.getLightColor(npc.level(), BlockPos.containing(a.add(0, 0.05, 0)));
            ribbon(buffer, pose.last(), a, b, (0.026F - 0.008F * from) * (0.55F + 0.45F * strength), from * 6 - age * 0.16F, to * 6 - age * 0.16F, light);
        }
    }

    private static Vec3 wobble(Vec3 point, float along, float age) {
        double size = 0.012 * along;
        return point.add(Mth.sin(age * 0.9F - along * 9) * size, 0, Mth.cos(age * 0.7F - along * 8) * size);
    }

    /** Two crossed strips, visible from every side. */
    private static void ribbon(VertexConsumer buffer, PoseStack.Pose pose, Vec3 a, Vec3 b, float width, float v0, float v1, int light) {
        Vec3 direction = b.subtract(a);
        Vec3 side = direction.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1.0E-8 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 up = side.cross(direction);
        up = up.lengthSqr() < 1.0E-8 ? new Vec3(0, 0, 1) : up.normalize();
        for (Vec3 across : new Vec3[]{side.scale(width), up.scale(width)}) {
            vertex(buffer, pose, a.subtract(across), 0, v0, light);
            vertex(buffer, pose, a.add(across), 1, v0, light);
            vertex(buffer, pose, b.add(across), 1, v1, light);
            vertex(buffer, pose, b.subtract(across), 0, v1, light);
        }
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, Vec3 point, float u, float v, int light) {
        buffer.vertex(pose.pose(), (float) point.x, (float) point.y, (float) point.z).color(255, 255, 255, 220).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), 0, 1, 0).endVertex();
    }
}
