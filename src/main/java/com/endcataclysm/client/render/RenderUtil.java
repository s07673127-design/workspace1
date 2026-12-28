package com.endcataclysm.client.render;

import com.endcataclysm.config.ClientConfig;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL30;

/** Shared drawing helpers. All light is drawn with screen blending, where black means "nothing". */
public final class RenderUtil {
    private RenderUtil() {
    }

    /** result = source + target * (1 - source): adds light but approaches white gently. */
    public static void screenBlend() {
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
    }

    public static void alphaBlend() {
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ZERO,
                GlStateManager.DestFactor.ONE);
    }

    public static void beginEffects() {
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /**
     * Draws straight to the main target. "Fabulous" graphics otherwise composite this stage by alpha, which additive
     * light does not have.
     */
    public static void onMainTarget(Runnable drawing) {
        int previous = GlStateManager.getBoundFramebuffer();
        Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
        drawing.run();
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, previous);
    }

    /** Restores the state vanilla expects between two render stages. */
    public static void endEffects() {
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
    }

    public static BufferBuilder beginColored() {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder builder = Tesselator.getInstance().getBuilder();
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        return builder;
    }

    public static BufferBuilder beginTextured(ResourceLocation texture) {
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, texture);
        BufferBuilder builder = Tesselator.getInstance().getBuilder();
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        return builder;
    }

    public static void draw(BufferBuilder builder) {
        BufferUploader.drawWithShader(builder.end());
    }

    /** Square facing the camera, centred at {@code direction * distance} on the sky. */
    public static void skySprite(BufferBuilder builder, Matrix4f pose, Vector3f direction, float distance, float size,
                                 float rotation, float r, float g, float b) {
        // Colours are stored as bytes: values above 1 would wrap around to dark.
        r = Math.min(r, 1.0F);
        g = Math.min(g, 1.0F);
        b = Math.min(b, 1.0F);
        // Tangent basis of the sky sphere. Straight up or down has no unique basis, any will do.
        float horizontal = Math.max(1.0E-4F, Mth.sqrt(direction.x * direction.x + direction.z * direction.z));
        float rx = -direction.z / horizontal;
        float rz = direction.x / horizontal;
        // up = right x direction, with right.y == 0
        float ux = -rz * direction.y;
        float uy = horizontal;
        float uz = rx * direction.y;
        float cos = Mth.cos(rotation) * size;
        float sin = Mth.sin(rotation) * size;
        float ax = rx * cos + ux * sin;
        float ay = uy * sin;
        float az = rz * cos + uz * sin;
        float bx = ux * cos - rx * sin;
        float by = uy * cos;
        float bz = uz * cos - rz * sin;
        float cx = direction.x * distance;
        float cy = direction.y * distance;
        float cz = direction.z * distance;
        builder.vertex(pose, cx - ax - bx, cy - ay - by, cz - az - bz).uv(0.0F, 1.0F).color(r, g, b, 1.0F).endVertex();
        builder.vertex(pose, cx - ax + bx, cy - ay + by, cz - az + bz).uv(0.0F, 0.0F).color(r, g, b, 1.0F).endVertex();
        builder.vertex(pose, cx + ax + bx, cy + ay + by, cz + az + bz).uv(1.0F, 0.0F).color(r, g, b, 1.0F).endVertex();
        builder.vertex(pose, cx + ax - bx, cy + ay - by, cz + az - bz).uv(1.0F, 1.0F).color(r, g, b, 1.0F).endVertex();
    }

    public static boolean simplified() {
        return ClientConfig.LOW_PARTICLE_MODE.get();
    }
}
