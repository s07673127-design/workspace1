package com.realisticlife.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.realisticlife.RealisticLife;
import com.realisticlife.config.ClientConfig;
import com.realisticlife.life.PlayerLife;
import com.realisticlife.registry.ModBlocks;
import com.realisticlife.toilet.Stream;
import com.realisticlife.toilet.ToiletInteraction;
import com.realisticlife.toilet.ToiletNeed;
import com.realisticlife.toilet.ToiletSurface;
import com.realisticlife.world.WasteBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Draws the stream and the falling lumps of running interactions of all visible players. */
@Mod.EventBusSubscriber(modid = RealisticLife.MOD_ID, value = Dist.CLIENT)
public final class ToiletEffects {
    private static final RenderType STREAM = RenderType.entityTranslucent(RealisticLife.id("textures/entity/stream.png"));
    private static final double VISIBLE_DISTANCE = 48.0;
    private static final float GROW_TICKS = 7.0F;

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

    /**
     * @param x,z  resting place from the middle of the heap, in pixels
     * @param row  0 on the ground, 1 and 2 on top of the others
     * @param yaw  direction in which it comes to lie
     */
    private record Lump(double x, double z, int row, float yaw, float length, float radius) {
    }

    /** The same numbers stand in tools/generate_assets.py for the model of the finished heap. */
    private static final Lump[] LUMPS = {
            new Lump(-2.0, -1.6, 0, 22.5F, 0.25F, 0.052F),
            new Lump(1.9, 0.8, 0, 112.5F, 0.17F, 0.058F),
            new Lump(-1.4, 2.4, 0, 67.5F, 0.2F, 0.05F),
            new Lump(1.3, -2.6, 0, 157.5F, 0.15F, 0.055F),
            new Lump(-0.5, 0.2, 1, 45F, 0.22F, 0.054F),
            new Lump(0.9, 1.1, 1, 135F, 0.13F, 0.048F),
            new Lump(0.1, 0.1, 2, 90F, 0.16F, 0.046F)};
    private static final int RINGS = 8;
    private static final int SIDES = 8;

    /** Where the lumps of one interaction come to rest: a landed lump stays there when the player turns. */
    private static final class Heap {
        private final int start;
        private final Vec3[] rest = new Vec3[LUMPS.length];

        private Heap(int start) {
            this.start = start;
        }
    }

    private static final Map<Player, Heap> HEAPS = new WeakHashMap<>();

    /** Lumps come out slowly at the back, drop one after another and lie in a heap until the layer takes their place. */
    private static void lumps(Player player, PlayerLife life, float ticks, float partialTick, PoseStack pose,
                              MultiBufferSource buffers) {
        Vec3 rear = ToiletSurface.rear(player.getPosition(partialTick),
                Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot), life.pose())
                .add(0.0, ToiletAnimation.seat(player, partialTick), 0.0);
        ToiletSurface surface = ToiletSurface.behind(player, life);
        boolean vanishes = surface.kind() != ToiletSurface.Kind.GROUND && surface.kind() != ToiletSurface.Kind.UNSUITABLE;
        Heap heap = HEAPS.get(player);
        if (heap == null || heap.start != life.animationStart()) {
            heap = new Heap(life.animationStart());
            HEAPS.put(player, heap);
        }
        TextureAtlasSprite sprite = Minecraft.getInstance().getBlockRenderer()
                .getBlockModelShaper().getParticleIcon(ModBlocks.WASTE.get().defaultBlockState());
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        for (int i = 0; i < LUMPS.length; i++) {
            Lump lump = LUMPS[i];
            float time = ticks - ToiletInteraction.lumpTick(i, life.actionDuration());
            float landed = time - ToiletInteraction.EMERGE_TICKS - ToiletInteraction.FALL_TICKS;
            if (time <= 0.0F || vanishes && landed >= 0.0F) {
                continue;
            }
            if (heap.rest[i] == null || time < ToiletInteraction.EMERGE_TICKS) {
                heap.rest[i] = rest(player, life, surface, rear, lump, vanishes);
            }
            Vec3 rest = heap.rest[i];
            float out = Mth.clamp(time / ToiletInteraction.EMERGE_TICKS, 0.0F, 1.0F);
            out = out * out * (3.0F - 2.0F * out);
            float fall = Mth.clamp((time - ToiletInteraction.EMERGE_TICKS) / ToiletInteraction.FALL_TICKS, 0.0F, 1.0F);
            // Falls faster and faster, tips over on the way and gives way a little when it lands.
            double hanging = rear.y - lump.length() * 0.5;
            double y = Mth.lerp(fall * fall, Math.max(hanging, rest.y), rest.y);
            float side = fall * fall * (3.0F - 2.0F * fall);
            float soft = landed > 0.0F ? Mth.sin(Math.min(1.0F, landed / 6.0F) * Mth.PI) : 0.0F;
            pose.pushPose();
            pose.translate(Mth.lerp(side, rear.x, rest.x), y - soft * lump.radius() * 0.3, Mth.lerp(side, rear.z, rest.z));
            pose.scale(1.0F + soft * 0.12F, 1.0F - soft * 0.3F, 1.0F + soft * 0.12F);
            pose.mulPose(Axis.YP.rotationDegrees(lump.yaw()));
            pose.mulPose(Axis.ZP.rotationDegrees(90.0F * side));
            int light = LevelRenderer.getLightColor(player.level(), BlockPos.containing(rear.x, Math.max(rear.y, rest.y) + 0.1, rear.z));
            tube(buffer, pose.last(), sprite, lump, out, light);
            pose.popPose();
        }
    }

    private static Vec3 rest(Player player, PlayerLife life, ToiletSurface surface, Vec3 rear, Lump lump, boolean vanishes) {
        BlockPos pos = surface.pos();
        if (vanishes) {
            return new Vec3(rear.x, pos.getY() + (surface.kind() == ToiletSurface.Kind.TOILET ? 0.3 : 0.8), rear.z);
        }
        BlockState state = player.level().getBlockState(pos);
        Vec3 middle = WasteBlock.middle(state.getBlock() instanceof WasteBlock ? state : ModBlocks.WASTE.get().at(pos, ToiletSurface.rear(player.position(), life)), pos);
        double ground = state.getBlock() instanceof WasteBlock ? WasteBlock.ground(state.getValue(WasteBlock.LAYERS) + 1)
                : Math.max(0.0, state.getShape(player.level(), pos).max(Direction.Axis.Y));
        return middle.add(lump.x() / 16.0, ground + lump.radius() + lump.row() * 0.085, lump.z() / 16.0);
    }

    /** A bent sausage with thin ends along the y axis around the origin; only its lower part while it still comes out. */
    private static void tube(VertexConsumer buffer, PoseStack.Pose pose, TextureAtlasSprite sprite, Lump lump, float out, int light) {
        for (int ring = 0; ring < RINGS; ring++) {
            float low = out * ring / RINGS;
            float high = out * (ring + 1) / RINGS;
            for (int side = 0; side < SIDES; side++) {
                float a = side * Mth.TWO_PI / SIDES;
                float b = (side + 1) * Mth.TWO_PI / SIDES;
                float u0 = sprite.getU(16.0 * side / SIDES);
                float u1 = sprite.getU(16.0 * (side + 1) / SIDES);
                float v0 = sprite.getV(16.0 * low);
                float v1 = sprite.getV(16.0 * high);
                float middle = (a + b) * 0.5F;
                // While it comes out, its upper end stays at the back of the player.
                float lift = (1.0F - out) * lump.length();
                point(buffer, pose, lump, low, a, u0, v0, lift, middle, light);
                point(buffer, pose, lump, low, b, u1, v0, lift, middle, light);
                point(buffer, pose, lump, high, b, u1, v1, lift, middle, light);
                point(buffer, pose, lump, high, a, u0, v1, lift, middle, light);
            }
        }
    }

    private static void point(VertexConsumer buffer, PoseStack.Pose pose, Lump lump, float along, float angle, float u,
                              float v, float lift, float normal, int light) {
        // Round ends and a few dents.
        float ends = Mth.sqrt(Math.max(0.0F, 1.0F - (float) Math.pow(Math.abs(along * 2.0F - 1.0F), 3.0)));
        float radius = lump.radius() * ends * (1.0F + 0.10F * Mth.sin(along * 15.0F + lump.yaw()));
        float bend = (along * 2.0F - 1.0F) * (along * 2.0F - 1.0F) * lump.length() * 0.12F;
        buffer.vertex(pose.pose(), Mth.cos(angle) * radius, (along - 0.5F) * lump.length() + lift, Mth.sin(angle) * radius + bend)
                .color(255, 255, 255, 255).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(), Mth.cos(normal), 0.0F, Mth.sin(normal)).endVertex();
    }
}
