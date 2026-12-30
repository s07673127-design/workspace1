package com.collidingplanets.client.render;

import com.collidingplanets.CollidingPlanets;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.lwjgl.opengl.GL30;

import java.io.IOException;
import java.io.InputStream;

/** A map of a planet with smooth filtering and smaller copies for the distance, which vanilla textures do not have. */
final class SurfaceMap extends AbstractTexture {
    static final ResourceLocation BLUE_WORLD = CollidingPlanets.id("textures/sky/blue_world.png");
    static final ResourceLocation BURNING_WORLD = CollidingPlanets.id("textures/sky/burning_world.png");
    static final ResourceLocation CLOUDS = CollidingPlanets.id("textures/sky/clouds.png");
    static final ResourceLocation WORLDS = CollidingPlanets.id("textures/sky/worlds.png");

    private final ResourceLocation file;

    private SurfaceMap(ResourceLocation file) {
        this.file = file;
    }

    /** The texture for a shader; loaded when it is needed for the first time. */
    static int id(ResourceLocation file) {
        var textures = Minecraft.getInstance().getTextureManager();
        if (!(textures.getTexture(file, null) instanceof SurfaceMap)) {
            textures.register(file, new SurfaceMap(file));
        }
        return textures.getTexture(file).getId();
    }

    @Override
    public void load(ResourceManager resources) throws IOException {
        RenderSystem.assertOnRenderThreadOrInit();
        try (InputStream in = resources.open(file); NativeImage image = NativeImage.read(NativeImage.Format.RGBA, in)) {
            int levels = file.equals(WORLDS) ? 4 : 9;
            TextureUtil.prepareImage(getId(), levels, image.getWidth(), image.getHeight());
            image.upload(0, 0, 0, 0, 0, image.getWidth(), image.getHeight(), true, false, true, false);
            bind();
            GL30.glGenerateMipmap(GL30.GL_TEXTURE_2D);
            GL30.glTexParameteri(GL30.GL_TEXTURE_2D, GL30.GL_TEXTURE_MIN_FILTER, GL30.GL_LINEAR_MIPMAP_LINEAR);
            GL30.glTexParameteri(GL30.GL_TEXTURE_2D, GL30.GL_TEXTURE_MAG_FILTER, GL30.GL_LINEAR);
            GL30.glTexParameteri(GL30.GL_TEXTURE_2D, GL30.GL_TEXTURE_WRAP_S, GL30.GL_REPEAT);
            GL30.glTexParameteri(GL30.GL_TEXTURE_2D, GL30.GL_TEXTURE_WRAP_T, GL30.GL_CLAMP_TO_EDGE);
        }
    }
}
