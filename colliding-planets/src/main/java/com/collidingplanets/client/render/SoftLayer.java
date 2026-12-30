package com.collidingplanets.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Light, gas and clouds have no sharp edges, so they are painted into a smaller picture that is then stretched over the
 * sky. At half the size only a quarter of the pixels has to be worked out.
 */
final class SoftLayer {
    private static RenderTarget target;

    private SoftLayer() {
    }

    /** @param scale part of the full width and height; 1 paints directly onto the sky */
    static void paint(double scale, ShaderInstance shader) {
        ShaderInstance stretch = SkyShaders.layer;
        if (scale >= 0.99 || stretch == null) {
            SkyRenderer.fullscreen(shader);
            return;
        }
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        int width = Math.max(1, (int) Math.ceil(main.width * scale));
        int height = Math.max(1, (int) Math.ceil(main.height * scale));
        int before = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        // One picture, large enough for all layers; each uses its lower left corner.
        if (target == null) {
            target = new TextureTarget(width, height, false, Minecraft.ON_OSX);
            target.setFilterMode(GlConst.GL_LINEAR);
        } else if (target.width < width || target.height < height || target.width > main.width || target.height > main.height) {
            target.resize(Math.min(main.width, Math.max(width, target.width)), Math.min(main.height, Math.max(height, target.height)), Minecraft.ON_OSX);
            target.setFilterMode(GlConst.GL_LINEAR);
        }
        GlStateManager._glBindFramebuffer(GlConst.GL_FRAMEBUFFER, target.frameBufferId);
        GlStateManager._viewport(0, 0, width, height);
        RenderSystem.clearColor(0.0F, 0.0F, 0.0F, 0.0F);
        RenderSystem.clear(GlConst.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        SkyRenderer.fullscreen(shader);
        GlStateManager._glBindFramebuffer(GlConst.GL_FRAMEBUFFER, before);
        GlStateManager._viewport(0, 0, main.width, main.height);
        RenderSystem.setShaderTexture(0, target.getColorTextureId());
        stretch.safeGetUniform("Part").set((float) width / target.width / main.width, (float) height / target.height / main.height,
                (width - 0.5F) / target.width, (height - 0.5F) / target.height);
        SkyRenderer.fullscreen(stretch);
    }
}
