package com.livingcape;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/** Hangs the cloth on the body as it is really drawn, whatever animation moved it, and draws it. */
public final class CapeRenderer {
    private static final ResourceLocation DARK = new ResourceLocation(LivingCape.ID, "textures/dark_cloak.png");
    private static final int C = Cloth.COLUMNS;
    private static final int FINE = 2;
    private static final int LINES = (Cloth.ROWS - 1) * FINE + 1;
    private static final float PX = 1 / 16F;
    private static final float HALF = 0.35F * PX;

    private static final Map<LivingEntity, Worn> WORN = new WeakHashMap<>();
    private static long frame;
    /** The matrix with which the drawing of a player began: from the space of the world, moved to their feet, to the screen. */
    private static final Matrix4f FEET = new Matrix4f();
    @Nullable
    private static LivingEntity drawn;

    private static final class Worn {
        final Cloth cloth = new Cloth();
        final Cloth.Air air = new Cloth.Air();
        /** In the space of the body, so that every further picture of the same frame shows the same shape. */
        final Vector3f[] shape = new Vector3f[Cloth.COUNT];
        long frame = -1;
        long time;
        @Nullable
        Level level;
    }

    private CapeRenderer() {
    }

    @SubscribeEvent
    public static void onFrame(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            frame++;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBegin(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity() instanceof AbstractClientPlayer) {
            drawn = event.getEntity();
            FEET.set(event.getPoseStack().last().pose());
        }
    }

    @Nullable
    private static ResourceLocation picture(AbstractClientPlayer player) {
        LivingCape.Mode mode = LivingCape.MODE.get();
        if (mode == LivingCape.Mode.OFF || player.isInvisible() || player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ElytraItem) {
            return null;
        }
        if (mode == LivingCape.Mode.DARK && player == Minecraft.getInstance().player) {
            return DARK;
        }
        return player.isCapeLoaded() && player.isModelPartShown(PlayerModelPart.CAPE) ? player.getCloakTextureLocation() : null;
    }

    public static void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, HumanoidModel<?> model, float partialTick) {
        ResourceLocation picture = picture(player);
        if (picture == null || drawn != player) {
            return;
        }
        Worn worn = WORN.computeIfAbsent(player, key -> new Worn());
        float back = player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? 2.75F : 3.7F;
        if (worn.frame != frame) {
            worn.frame = frame;
            move(worn, pose, player, model, partialTick, back);
        }
        pose.pushPose();
        model.body.translateAndRotate(pose);
        draw(worn.shape, pose.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(picture)), light);
        pose.popPose();
    }

    private static Matrix4d part(Matrix4f base, ModelPart part, Vector3d feet) {
        PoseStack stack = new PoseStack();
        stack.last().pose().set(base);
        part.translateAndRotate(stack);
        return new Matrix4d().translation(feet).mul(new Matrix4d(stack.last().pose()));
    }

    private static void move(Worn worn, PoseStack pose, AbstractClientPlayer player, HumanoidModel<?> model, float partialTick, float back) {
        Vector3d feet = new Vector3d(Mth.lerp(partialTick, player.xOld, player.getX()), Mth.lerp(partialTick, player.yOld, player.getY()),
                Mth.lerp(partialTick, player.zOld, player.getZ()));
        Matrix4f root = new Matrix4f(FEET).invert().mul(pose.last().pose());
        Matrix4d body = part(root, model.body, feet);
        long now = System.nanoTime();
        double seconds = Minecraft.getInstance().isPaused() ? 0 : (now - worn.time) / 1e9;
        worn.time = now;
        if (worn.level != player.level() || seconds > 1 || worn.cloth.moved(body, back) > 4) {
            worn.cloth.reset(body, back);
            worn.level = player.level();
            seconds = 0.1;
        }
        if (seconds > 0) {
            Cloth.Box[] boxes = {
                    Cloth.Box.of(body, 5.6, 0, 12.5, -3, back),
                    Cloth.Box.of(part(root, model.head, feet), 5, -9, 0, -5, 4.9),
                    Cloth.Box.of(part(root, model.rightLeg, feet), 2.9, -1, 12.5, -3, back),
                    Cloth.Box.of(part(root, model.leftLeg, feet), 2.9, -1, 12.5, -3, back)};
            surroundings(worn, player, body, now / 1e9);
            worn.cloth.step(Math.min(seconds, 0.15), body, back, boxes, worn.air);
        }
        Matrix4d toBody = new Matrix4d(body).invert();
        Vector3d place = new Vector3d();
        for (int i = 0; i < Cloth.COUNT; i++) {
            toBody.transformPosition(worn.cloth.places[i], place);
            if (worn.shape[i] == null) {
                worn.shape[i] = new Vector3f();
            }
            worn.shape[i].set(place.x, place.y, place.z);
        }
    }

    private static void surroundings(Worn worn, AbstractClientPlayer player, Matrix4d body, double time) {
        Cloth.Air air = worn.air;
        Level level = player.level();
        boolean water = player.isInWater();
        air.gravity = water ? 2 : 11;
        air.drag = water ? 5 : 2.1;
        boolean outside = !water && level.canSeeSky(player.blockPosition().above());
        double strength = LivingCape.WIND.get() * (outside ? level.isThundering() ? 2.6 : level.isRaining() ? 1.6 : 0.9 : 0.12);
        double gust = 0.55 + 0.45 * Math.sin(time * 0.7) * Math.sin(time * 0.23 + 1);
        double way = 0.8 + 0.5 * Math.sin(time * 0.05);
        air.wind.set(Math.cos(way) * strength * gust + 0.25 * strength * Math.sin(time * 5.1), 0.15 * strength * Math.sin(time * 3.7),
                Math.sin(way) * strength * gust + 0.25 * strength * Math.cos(time * 4.3));
        // Lying on the back: the cloth stays between body and ground.
        boolean under = body.transformDirection(new Vector3d(0, 0, 1)).normalize().y < -0.5;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < Cloth.COUNT; i++) {
            air.floor[i] = Double.NEGATIVE_INFINITY;
            if (under || i < 4 * C) {
                continue;
            }
            Vector3d place = worn.cloth.places[i];
            at.set(place.x, place.y - 0.06, place.z);
            var shape = level.getBlockState(at).getCollisionShape(level, at);
            if (!shape.isEmpty()) {
                double top = at.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
                // Only from above; a wall beside the player does not lift the cape.
                if (place.y > top - 0.3 && top <= player.getY() + 0.6) {
                    air.floor[i] = top + 0.03;
                }
            }
        }
    }

    // Drawing

    private static void curve(Vector3f[] shape, int column, int line, Vector3f out) {
        int row = Math.min(line / FINE, Cloth.ROWS - 2);
        float t = line / (float) FINE - row;
        Vector3f b = shape[row * C + column];
        Vector3f c = shape[(row + 1) * C + column];
        Vector3f a = row == 0 ? b : shape[(row - 1) * C + column];
        Vector3f d = row == Cloth.ROWS - 2 ? c : shape[(row + 2) * C + column];
        out.set(Mth.catmullrom(t, a.x, b.x, c.x, d.x), Mth.catmullrom(t, a.y, b.y, c.y, d.y), Mth.catmullrom(t, a.z, b.z, c.z, d.z));
    }

    private static void draw(Vector3f[] shape, PoseStack.Pose pose, VertexConsumer buffer, int light) {
        Vector3f[] points = new Vector3f[LINES * C];
        for (int i = 0; i < points.length; i++) {
            curve(shape, i % C, i / C, points[i] = new Vector3f());
        }
        Vector3f[] out = new Vector3f[points.length];
        for (int line = 0; line < LINES; line++) {
            for (int c = 0; c < C; c++) {
                Vector3f across = new Vector3f(points[line * C + Math.min(c + 1, C - 1)]).sub(points[line * C + Math.max(c - 1, 0)]);
                Vector3f down = new Vector3f(points[Math.min(line + 1, LINES - 1) * C + c]).sub(points[Math.max(line - 1, 0) * C + c]);
                Vector3f normal = across.cross(down);
                out[line * C + c] = normal.lengthSquared() < 1e-12F ? new Vector3f(0, 0, 1) : normal.normalize();
            }
        }
        for (int line = 0; line < LINES - 1; line++) {
            float v0 = (1 + 16F * line / (LINES - 1)) / 32;
            float v1 = (1 + 16F * (line + 1) / (LINES - 1)) / 32;
            for (int c = 0; c < C - 1; c++) {
                int a = line * C + c;
                int b = a + 1;
                // Column 0 is at the right hand side of the player.
                float left = (11 - 10F * c / (C - 1)) / 64;
                float right = (11 - 10F * (c + 1) / (C - 1)) / 64;
                quad(pose, buffer, light, points, out, HALF, 1, a, b, b + C, a + C, left, right, v0, v1);
                float in0 = (12 + 10F * c / (C - 1)) / 64;
                float in1 = (12 + 10F * (c + 1) / (C - 1)) / 64;
                quad(pose, buffer, light, points, out, -HALF, -1, b, a, a + C, b + C, in1, in0, v0, v1);
            }
            edge(pose, buffer, light, points, out, line * C, (line + 1) * C, 11F / 64, 12F / 64, v0, v1, false);
            edge(pose, buffer, light, points, out, line * C + C - 1, (line + 1) * C + C - 1, 0, 1F / 64, v0, v1, true);
        }
        for (int c = 0; c < C - 1; c++) {
            float u0 = (11 - 10F * c / (C - 1)) / 64;
            float u1 = (11 - 10F * (c + 1) / (C - 1)) / 64;
            rim(pose, buffer, light, points, out, c, c + 1, u0, u1, 0, 1F / 32, -1);
            int last = (LINES - 1) * C;
            rim(pose, buffer, light, points, out, last + c, last + c + 1, u0 + 10F / 64, u1 + 10F / 64, 0, 1F / 32, 1);
        }
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int light, Vector3f[] points, Vector3f[] out, float off, float sign,
                             int a, int b, int c, int d, float u0, float u1, float v0, float v1) {
        vertex(pose, buffer, light, points[a], out[a], off, out[a], sign, u0, v0);
        vertex(pose, buffer, light, points[b], out[b], off, out[b], sign, u1, v0);
        vertex(pose, buffer, light, points[c], out[c], off, out[c], sign, u1, v1);
        vertex(pose, buffer, light, points[d], out[d], off, out[d], sign, u0, v1);
    }

    private static void edge(PoseStack.Pose pose, VertexConsumer buffer, int light, Vector3f[] points, Vector3f[] out, int a, int b, float u0, float u1,
                             float v0, float v1, boolean left) {
        Vector3f side = new Vector3f(points[left ? a : a + 1]).sub(points[left ? a - 1 : a]).normalize();
        float sign = left ? 1 : -1;
        vertex(pose, buffer, light, points[a], out[a], HALF, side, sign, u0, v0);
        vertex(pose, buffer, light, points[b], out[b], HALF, side, sign, u0, v1);
        vertex(pose, buffer, light, points[b], out[b], -HALF, side, sign, u1, v1);
        vertex(pose, buffer, light, points[a], out[a], -HALF, side, sign, u1, v0);
    }

    private static void rim(PoseStack.Pose pose, VertexConsumer buffer, int light, Vector3f[] points, Vector3f[] out, int a, int b, float u0, float u1,
                            float v0, float v1, float down) {
        Vector3f normal = new Vector3f(0, down, 0);
        vertex(pose, buffer, light, points[a], out[a], HALF, normal, 1, u0, v0);
        vertex(pose, buffer, light, points[b], out[b], HALF, normal, 1, u1, v0);
        vertex(pose, buffer, light, points[b], out[b], -HALF, normal, 1, u1, v1);
        vertex(pose, buffer, light, points[a], out[a], -HALF, normal, 1, u0, v1);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int light, Vector3f at, Vector3f way, float off, Vector3f normal, float sign, float u, float v) {
        buffer.vertex(pose.pose(), at.x + way.x * off, at.y + way.y * off, at.z + way.z * off).color(255, 255, 255, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), normal.x * sign, normal.y * sign, normal.z * sign).endVertex();
    }
}
