package com.mcatogether.client;

import com.mcatogether.Act;
import com.mcatogether.McaTogether;
import com.mcatogether.Net;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/** How urgent the toilet is for the villagers: bars in the window, a sign above the head when it is urgent. */
public final class NeedSigns {
    private static final ResourceLocation[] ICONS = {McaTogether.id("textures/gui/pee.png"), McaTogether.id("textures/gui/poop.png")};
    private static final int[] COLORS = {0xFFF2D24A, 0xFF9A6236};
    private static final int URGENT = 85;
    private static final Map<Integer, Net.Needs> KNOWN = new HashMap<>();

    private NeedSigns() {
    }

    public static void put(Net.Needs needs) {
        KNOWN.put(needs.npc(), needs);
    }

    static void clear() {
        KNOWN.clear();
    }

    @Nullable
    static Net.Needs of(LivingEntity npc) {
        return KNOWN.get(npc.getId());
    }

    static void bars(GuiGraphics graphics, LivingEntity npc, int x, int y, int wide) {
        Net.Needs needs = of(npc);
        if (needs == null) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            int value = i == 0 ? needs.pee() : needs.poop();
            int top = y + i * 18;
            graphics.blit(ICONS[i], x, top, 0, 0, 16, 16, 16, 16);
            graphics.fill(x + 20, top + 3, x + wide, top + 13, 0xFF000000);
            graphics.fill(x + 21, top + 4, x + 21 + (wide - 22) * value / 100, top + 12, value >= URGENT && System.currentTimeMillis() / 400 % 2 == 0 ? 0xFFE05050 : COLORS[i]);
            graphics.drawCenteredString(Minecraft.getInstance().font, Component.literal(value + "%"), x + 10 + wide / 2, top + 4, 0xFFFFFF);
        }
    }

    /** Above the name, turned to the camera. */
    static void draw(VillagerEntityMCA npc, PoseStack pose, MultiBufferSource buffers) {
        Net.Needs needs = of(npc);
        Stage.Role role = Stage.of(npc);
        boolean busy = role != null && !role.act().toilet();
        if (needs == null || busy || npc.isInvisible() || npc.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > 24 * 24) {
            return;
        }
        boolean[] show = {needs.pee() >= URGENT || role != null && role.act() == Act.PEE, needs.poop() >= URGENT || role != null && role.act() == Act.POOP};
        int count = (show[0] ? 1 : 0) + (show[1] ? 1 : 0);
        if (count == 0) {
            return;
        }
        pose.pushPose();
        pose.translate(0, npc.getBbHeight() + 0.85 + Math.sin((npc.tickCount % 1000) * 0.15) * 0.04, 0);
        pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        float x = -0.19F * count;
        for (int i = 0; i < 2; i++) {
            if (show[i]) {
                quad(pose.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(ICONS[i])), x, 0.38F);
                x += 0.38F;
            }
        }
        pose.popPose();
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, float x, float size) {
        float[][] corners = {{0, 0, 1, 1}, {1, 0, 0, 1}, {1, 1, 0, 0}, {0, 1, 1, 0}};
        Matrix4f place = pose.pose();
        Matrix3f normal = pose.normal();
        for (float[] corner : corners) {
            buffer.vertex(place, x + corner[0] * size, corner[1] * size, 0).color(255, 255, 255, 255).uv(corner[2], corner[3])
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(normal, 0, 1, 0).endVertex();
        }
    }
}
