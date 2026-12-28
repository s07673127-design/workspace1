package com.realisticlife.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.realisticlife.RealisticLife;
import com.realisticlife.config.ClientConfig;
import com.realisticlife.life.PlayerLife;
import com.realisticlife.registry.ModBlocks;
import com.realisticlife.toilet.Stream;
import com.realisticlife.toilet.ToiletInteraction;
import com.realisticlife.toilet.ToiletNeed;
import com.realisticlife.toilet.ToiletPose;
import com.realisticlife.toilet.ToiletSurface;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** Draws the stream and the falling lumps of running interactions of all visible players. */
@Mod.EventBusSubscriber(modid = RealisticLife.MOD_ID, value = Dist.CLIENT)
public final class ToiletEffects {
    private static final RenderType STREAM = RenderType.entityTranslucent(RealisticLife.id("textures/entity/stream.png"));
    private static final double VISIBLE_DISTANCE = 48.0;
    private static final float GROW_TICKS = 7.0F;
    private static final float FALL_TICKS = 6.0F;

    private ToiletEffects() {
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || minecraft.level == null
                || !ClientConfig.TOILET_ANIMATIONS.get()) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        boolean drawn = false;
        for (Player player : minecraft.level.players()) {
            PlayerLife life = PlayerLife.get(player);
            if (life == null || life.action() == null || !life.isAdult() || player.isInvisible() || player.isSpectator()
                    || player.distanceToSqr(camera) > VISIBLE_DISTANCE * VISIBLE_DISTANCE) {
                continue;
            }
            PoseStack pose = event.getPoseStack();
            pose.pushPose();
            pose.translate(-camera.x, -camera.y, -camera.z);
            float ticks = player.tickCount + event.getPartialTick() - life.animationStart();
            if (life.action() == ToiletNeed.URINATION) {
                stream(player, life, ticks, event.getPartialTick(), pose, buffers);
            } else {
                lumps(player, life, ticks, event.getPartialTick(), pose, buffers);
            }
            pose.popPose();
            drawn = true;
        }
        if (drawn) {
            buffers.endBatch();
        }
    }

    // ---- stream ----------------------------------------------------------------------------------------------------

    private static void stream(Player player, PlayerLife life, float ticks, float partialTick, PoseStack pose,
                               MultiBufferSource buffers) {
        // Grows out to its full length at the start and breaks off from the player at the end.
        float head = (ticks - ToiletInteraction.STREAM_DELAY) / GROW_TICKS;
        float tail = (ticks - life.actionDuration() + GROW_TICKS) / GROW_TICKS;
        if (head <= 0.0F || tail >= 1.0F) {
            return;
        }
        List<Vec3> points = Stream.trace(player, player.getPosition(partialTick), player.getViewYRot(partialTick),
                player.getViewXRot(partialTick), life.pose(), !life.isFemale(), life.streamRange(),
                ToiletAnimation.scale(player)).points();
        VertexConsumer buffer = buffers.getBuffer(STREAM);
        int segments = points.size() - 1;
        for (int i = 0; i < segments; i++) {
            float from = i / (float) segments;
            float to = (i + 1) / (float) segments;
            if (to <= tail || from >= head) {
                continue;
            }
            Vec3 a = wobble(points.get(i), from, ticks);
            Vec3 b = wobble(points.get(i + 1), to, ticks);
            int light = LevelRenderer.getLightColor(player.level(), BlockPos.containing(a.add(0.0, 0.05, 0.0)));
            ribbon(buffer, pose.last(), a, b, 0.026F - 0.008F * from, from * 6.0F - ticks * 0.16F,
                    to * 6.0F - ticks * 0.16F, light);
        }
    }

    private static Vec3 wobble(Vec3 point, float along, float ticks) {
        double size = 0.012 * along;
        return point.add(Mth.sin(ticks * 0.9F - along * 9.0F) * size, 0.0, Mth.cos(ticks * 0.7F - along * 8.0F) * size);
    }

    /** Two crossed strips, visible from every side. */
    private static void ribbon(VertexConsumer buffer, PoseStack.Pose pose, Vec3 a, Vec3 b, float width, float v0, float v1,
                               int light) {
        Vec3 direction = b.subtract(a);
        Vec3 side = direction.cross(new Vec3(0.0, 1.0, 0.0));
        side = side.lengthSqr() < 1.0E-8 ? new Vec3(1.0, 0.0, 0.0) : side.normalize();
        Vec3 up = side.cross(direction);
        up = up.lengthSqr() < 1.0E-8 ? new Vec3(0.0, 0.0, 1.0) : up.normalize();
        for (Vec3 across : new Vec3[]{side.scale(width), up.scale(width)}) {
            vertex(buffer, pose, a.subtract(across), 0.0F, v0, light);
            vertex(buffer, pose, a.add(across), 1.0F, v0, light);
            vertex(buffer, pose, b.add(across), 1.0F, v1, light);
            vertex(buffer, pose, b.subtract(across), 0.0F, v1, light);
        }
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, Vec3 point, float u, float v, int light) {
        buffer.vertex(pose.pose(), (float) point.x, (float) point.y, (float) point.z).color(255, 255, 255, 220).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), 0.0F, 1.0F, 0.0F).endVertex();
    }

    // ---- lumps -----------------------------------------------------------------------------------------------------

    /** Small lumps fall one after another and stay until the finished layer takes their place. */
    private static void lumps(Player player, PlayerLife life, float ticks, float partialTick, PoseStack pose,
                              MultiBufferSource buffers) {
        Vec3 feet = player.getPosition(partialTick);
        ToiletSurface surface = ToiletSurface.find(player.level(), BlockPos.containing(feet.add(0.0, 0.05, 0.0)));
        BlockPos pos = surface.pos();
        boolean vanishes = surface.kind() != ToiletSurface.Kind.GROUND && surface.kind() != ToiletSurface.Kind.UNSUITABLE;
        double floor = switch (surface.kind()) {
            case GROUND, UNSUITABLE -> pos.getY() + Math.max(0.0,
                    player.level().getBlockState(pos).getShape(player.level(), pos).max(Direction.Axis.Y));
            case TOILET -> pos.getY() + 0.3;
            default -> pos.getY() + 0.8;
        };
        Vec3 back = Vec3.directionFromRotation(0.0F, player.yBodyRot).scale(life.pose() == ToiletPose.STANDING ? 0.0 : -0.2);
        Vec3 from = feet.add(back).add(0.0, Math.max(0.2, 0.62 - life.pose().drop(ToiletNeed.DEFECATION)), 0.0);
        BlockState lump = ModBlocks.WASTE.get().defaultBlockState();
        for (int i = 0; i < ToiletInteraction.LUMPS; i++) {
            float time = ticks - ToiletInteraction.lumpTick(i, life.actionDuration());
            if (time < 0.0F || vanishes && time > FALL_TICKS) {
                continue;
            }
            float fall = Math.min(1.0F, time / FALL_TICKS);
            double angle = i * 2.4 + 0.6;
            Vec3 rest = new Vec3(pos.getX() + 0.5 + Math.cos(angle) * 0.14, floor, pos.getZ() + 0.5 + Math.sin(angle) * 0.14);
            double y = Mth.lerp(fall * fall, Math.max(from.y, floor), rest.y);
            // Flattens a little when it lands.
            float squash = fall < 1.0F ? 1.0F : 1.0F - 0.25F * Mth.sin(Math.min(1.0F, (time - FALL_TICKS) / 4.0F) * Mth.PI);
            float size = 0.62F * Math.min(1.0F, 0.4F + time * 0.2F);
            pose.pushPose();
            pose.translate(Mth.lerp(fall, from.x, rest.x), y, Mth.lerp(fall, from.z, rest.z));
            pose.scale(size, size * 1.5F * squash, size);
            pose.translate(-0.5F, 0.0F, -0.5F);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(lump, pose, buffers,
                    LevelRenderer.getLightColor(player.level(), BlockPos.containing(rest.add(0.0, 0.1, 0.0))),
                    OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            pose.popPose();
        }
    }
}
