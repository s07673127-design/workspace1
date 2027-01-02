package com.netherweather.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.netherweather.NetherWeather;
import com.netherweather.client.ClientWeather;
import com.netherweather.client.StormEvents;
import com.netherweather.client.ZoneLook;
import com.netherweather.client.ZoneMap;
import com.netherweather.config.ClientConfig;
import com.netherweather.config.GraphicsPreset;
import com.netherweather.weather.WeatherZone;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.util.List;

/**
 * Draws the weather into the world. The depth buffer tells the passes where every pixel is, so fog has real depth, lies
 * behind and in front of things correctly, deposits stick to surfaces and flashes light up what is near them.
 */
public final class WeatherRenderer {
    private static final ResourceLocation NOISE = NetherWeather.id("textures/environment/noise.png");
    private static final ResourceLocation PARTICLES = NetherWeather.id("textures/particle/weather_atlas.png");
    private static final float FOG_DISTANCE = 104.0F;
    /** Period of the deposit pattern in blocks. */
    private static final double COVER_PERIOD = 512.0;

    private static WeatherMapTextures map;
    private static RenderTarget depthCopy;
    private static RenderTarget fogTarget;
    private static RenderTarget smoothTarget;
    private static boolean depthReady;

    private WeatherRenderer() {
    }

    private static boolean passesEnabled(GraphicsPreset preset) {
        return preset != GraphicsPreset.LOW && !ShaderPackCheck.isPackActive() && WeatherShaders.volumetric != null
                && WeatherShaders.composite != null && WeatherShaders.denoise != null && WeatherShaders.surface != null;
    }

    /** After the terrain and before the particles: deposits, light and volumetric fog. */
    public static void renderPasses(PoseStack poseStack, Matrix4f projection, Camera camera, float partialTick) {
        depthReady = false;
        GraphicsPreset preset = ClientConfig.PRESET.get();
        ClientWeather weather = ClientWeather.get();
        if (!passesEnabled(preset) || !isWeatherAround(weather)) {
            return;
        }
        boolean fog = ClientConfig.VOLUMETRIC_FOG.get();
        boolean surface = preset.surface() && ClientConfig.SURFACE_EFFECTS.get();

        int previousTarget = GlStateManager.getBoundFramebuffer();
        copyDepth();
        if (map == null) {
            map = new WeatherMapTextures();
        }
        map.update(weather, Minecraft.getInstance().level.getGameTime());

        Matrix4f inverse = new Matrix4f(projection).mul(poseStack.last().pose()).invert();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();

        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (surface) {
            main.bindWrite(true);
            drawSurface(weather, inverse, camera.getPosition(), partialTick);
        }
        if (fog) {
            drawFog(weather, preset, inverse, camera.getPosition(), partialTick, main);
        }

        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        main.bindWrite(true);
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, previousTarget);
    }

    private static boolean isWeatherAround(ClientWeather weather) {
        for (int zone = 0; zone < WeatherZone.COUNT; zone++) {
            if (weather.intensity(zone) > 0.004F || weather.cover(zone) > 0.004F) {
                return true;
            }
        }
        return false;
    }

    private static void copyDepth() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (depthCopy == null || depthCopy.width != main.width || depthCopy.height != main.height
                || depthCopy.isStencilEnabled() != main.isStencilEnabled()) {
            if (depthCopy != null) {
                depthCopy.destroyBuffers();
            }
            depthCopy = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            // Depth can only be copied between buffers of the same format.
            if (main.isStencilEnabled()) {
                depthCopy.enableStencil();
            }
        }
        depthCopy.copyDepthFrom(main);
        depthReady = true;
    }

    private static void drawSurface(ClientWeather weather, Matrix4f inverse, Vec3 camera, float partialTick) {
        ShaderInstance shader = WeatherShaders.surface;
        common(shader, weather, inverse, camera, partialTick);
        shader.setSampler("CoverSampler", map.cover);
        shader.safeGetUniform("PatternOrigin").set((float) Mth.positiveModulo(camera.x, COVER_PERIOD),
                (float) Mth.positiveModulo(camera.y, COVER_PERIOD), (float) Mth.positiveModulo(camera.z, COVER_PERIOD));
        RenderSystem.enableBlend();

        boolean covered = false;
        boolean stormy = false;
        for (int zone = 0; zone < WeatherZone.COUNT; zone++) {
            covered |= weather.cover(zone) > 0.004F;
            stormy |= ClientWeather.storminess(weather.intensity(zone)) > 0.002F;
        }
        double time = weather.time(partialTick);
        boolean reduced = ClientConfig.REDUCE_FLASHES.get();
        for (StormEvents.Flash flash : weather.events().flashes()) {
            stormy |= flash.light(time, reduced) > 0.0F;
        }

        // Each of both goes over the whole screen, so they only run when there is something to draw.
        if (covered) {
            drawDeposits(shader);
        }
        if (stormy) {
            drawLight(shader);
        }
    }

    private static void drawDeposits(ShaderInstance shader) {
        shader.safeGetUniform("Mode").set(0.0F);
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ZERO,
                GlStateManager.DestFactor.ONE);
        fullScreen(shader);
    }

    private static void drawLight(ShaderInstance shader) {
        // target = 2 * source * target: darkens below 0.5 and brightens above.
        shader.safeGetUniform("Mode").set(1.0F);
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.DST_COLOR, GlStateManager.DestFactor.SRC_COLOR,
                GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
        fullScreen(shader);
    }

    private static void drawFog(ClientWeather weather, GraphicsPreset preset, Matrix4f inverse, Vec3 camera,
                                float partialTick, RenderTarget main) {
        int width = Math.max(1, Math.round(main.width * preset.fogScale()));
        int height = Math.max(1, Math.round(main.height * preset.fogScale()));
        fogTarget = sized(fogTarget, width, height);
        smoothTarget = sized(smoothTarget, width, height);

        ShaderInstance shader = WeatherShaders.volumetric;
        common(shader, weather, inverse, camera, partialTick);
        shader.safeGetUniform("Steps").set((float) preset.fogSteps());
        double period = ClientWeather.DRIFT_PERIOD;
        shader.safeGetUniform("NoiseOrigin").set(
                (float) Mth.positiveModulo(camera.x - weather.drift(0, partialTick), period),
                (float) Mth.positiveModulo(camera.y - weather.drift(1, partialTick), period),
                (float) Mth.positiveModulo(camera.z - weather.drift(2, partialTick), period));
        fogTarget.bindWrite(true);
        RenderSystem.disableBlend();
        fullScreen(shader);

        // Smoothed while it is still small: a few thousand pixels instead of all pixels of the screen.
        shader = WeatherShaders.denoise;
        shader.setSampler("DepthSampler", depthCopy.getDepthTextureId());
        shader.setSampler("FogSampler", fogTarget.getColorTextureId());
        shader.safeGetUniform("FogSize").set((float) width, (float) height);
        smoothTarget.bindWrite(true);
        fullScreen(shader);

        shader = WeatherShaders.composite;
        shader.setSampler("DepthSampler", depthCopy.getDepthTextureId());
        shader.setSampler("FogSampler", smoothTarget.getColorTextureId());
        shader.safeGetUniform("FogSize").set((float) width, (float) height);
        main.bindWrite(true);
        RenderSystem.enableBlend();
        premultipliedBlend();
        fullScreen(shader);
    }

    private static RenderTarget sized(RenderTarget target, int width, int height) {
        if (target == null) {
            return new TextureTarget(width, height, false, Minecraft.ON_OSX);
        }
        if (target.width != width || target.height != height) {
            target.resize(width, height, Minecraft.ON_OSX);
        }
        return target;
    }

    private static void common(ShaderInstance shader, ClientWeather weather, Matrix4f inverse, Vec3 camera,
                               float partialTick) {
        double time = weather.time(partialTick);
        shader.setSampler("DepthSampler", depthCopy.getDepthTextureId());
        AbstractTexture noise = Minecraft.getInstance().getTextureManager().getTexture(NOISE);
        shader.setSampler("NoiseSampler", noise);
        shader.setSampler("ZoneSampler", map.fog);
        shader.setSampler("InfoSampler", map.info);
        shader.safeGetUniform("InvViewProj").set(inverse);
        shader.safeGetUniform("MapOrigin").set((float) (weather.map().worldX() - camera.x),
                (float) (weather.map().worldZ() - camera.z));
        shader.safeGetUniform("MapSize").set((float) (ZoneMap.SIZE * ZoneMap.CELL));
        shader.safeGetUniform("Time").set((float) (time % 72000.0));
        shader.safeGetUniform("MaxDistance").set(Math.min(FOG_DISTANCE,
                Minecraft.getInstance().options.getEffectiveRenderDistance() * 16.0F));
        shader.safeGetUniform("MaxDensity").set(WeatherMapTextures.MAX_DENSITY);
        shader.safeGetUniform("Shelter").set(weather.shelter(partialTick));

        List<StormEvents.Flash> flashes = weather.events().flashes();
        List<StormEvents.Vortex> vortices = weather.events().vortices();
        boolean reduced = ClientConfig.REDUCE_FLASHES.get();
        for (int i = 0; i < StormEvents.MAX_VISIBLE; i++) {
            StormEvents.Flash flash = i < flashes.size() ? flashes.get(i) : null;
            shader.safeGetUniform("Flash" + i).set(flash == null ? 0.0F : (float) (flash.x() - camera.x),
                    flash == null ? 0.0F : (float) (flash.y() - camera.y),
                    flash == null ? 0.0F : (float) (flash.z() - camera.z),
                    flash == null ? 0.0F : flash.light(time, reduced));
            float[] color = flash == null ? ZoneLook.EMBER.flash : ZoneLook.of(flash.zone()).flash;
            shader.safeGetUniform("FlashColor" + i).set(color[0], color[1], color[2]);
            StormEvents.Vortex vortex = i < vortices.size() ? vortices.get(i) : null;
            shader.safeGetUniform("Vortex" + i).set(vortex == null ? 0.0F : (float) (vortex.x(time) - camera.x),
                    vortex == null ? 0.0F : (float) (vortex.z(time) - camera.z),
                    vortex == null ? 0.0F : vortex.power(time),
                    vortex != null && vortex.clockwise() ? 1.0F : -1.0F);
        }
    }

    private static void premultipliedBlend() {
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
    }

    private static void fullScreen(ShaderInstance shader) {
        RenderSystem.setShader(() -> shader);
        BufferBuilder builder = Tesselator.getInstance().getBuilder();
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        builder.vertex(-1.0, -1.0, 0.0).endVertex();
        builder.vertex(1.0, -1.0, 0.0).endVertex();
        builder.vertex(1.0, 1.0, 0.0).endVertex();
        builder.vertex(-1.0, 1.0, 0.0).endVertex();
        BufferUploader.drawWithShader(builder.end());
    }

    /** Together with the vanilla particles. */
    public static void renderParticles(PoseStack poseStack, Camera camera, float partialTick) {
        ClientWeather weather = ClientWeather.get();
        ShaderInstance shader = WeatherShaders.particle;
        if (weather.particles().count() == 0 || shader == null) {
            return;
        }
        int previousTarget = GlStateManager.getBoundFramebuffer();
        // "Fabulous" graphics would composite by alpha, which glowing particles do not have.
        Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        premultipliedBlend();
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, PARTICLES);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        shader.setSampler("DepthSampler", depthReady ? depthCopy.getDepthTextureId()
                : Minecraft.getInstance().getTextureManager().getTexture(NOISE));
        shader.safeGetUniform("SoftEdges").set(depthReady ? 1.0F : 0.0F);

        float reach = Math.min(ClientConfig.PRESET.get().radius(),
                Minecraft.getInstance().options.getEffectiveRenderDistance() * 12.0F);
        BufferBuilder builder = Tesselator.getInstance().getBuilder();
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        weather.particles().addTo(builder, poseStack.last().pose(), camera, weather, partialTick, reach,
                RenderSystem.getProjectionMatrix());
        BufferUploader.drawWithShader(builder.end());

        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, previousTarget);
    }
}
