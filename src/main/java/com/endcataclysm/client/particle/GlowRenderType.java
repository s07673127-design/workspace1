package com.endcataclysm.client.particle;

import com.endcataclysm.client.render.RenderUtil;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;

/**
 * Screen-blended particles: light is added without ever clipping to flat white, and black texels are invisible. The
 * vanilla particle shader discards faint pixels, which would give soft sprites a hard rim, hence the plain shader.
 */
public final class GlowRenderType implements ParticleRenderType {
    public static final GlowRenderType INSTANCE = new GlowRenderType();

    private GlowRenderType() {
    }

    @Override
    public void begin(BufferBuilder builder, TextureManager textures) {
        // "Fabulous" graphics composite particles by alpha, which additive light has none of; draw to the main target.
        if (Minecraft.getInstance().levelRenderer.getParticlesTarget() != null) {
            Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
        }
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderUtil.screenBlend();
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
    }

    @Override
    public void end(Tesselator tesselator) {
        tesselator.end();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderTarget particles = Minecraft.getInstance().levelRenderer.getParticlesTarget();
        if (particles != null) {
            particles.bindWrite(false);
        }
    }

    @Override
    public String toString() {
        return "endcataclysm:glow";
    }
}
