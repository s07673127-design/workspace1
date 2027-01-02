package com.collidingplanets.client.render;

import com.collidingplanets.CollidingPlanets;
import com.collidingplanets.client.CameraShake;
import com.collidingplanets.client.SkyFrame;
import com.collidingplanets.config.ClientConfig;
import com.collidingplanets.event.ActiveEvent;
import com.collidingplanets.event.CosmicEvent;
import com.collidingplanets.sky.FinaleTimeline;
import com.collidingplanets.sky.PlanetPath;
import com.collidingplanets.sky.Smooth;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Paints everything over the finished vanilla sky and below clouds and landscape. The sky of vanilla or of other mods
 * stays as it is. With an active shader pack the picture is painted at the very end, only where the sky can be seen.
 */
@Mod.EventBusSubscriber(modid = CollidingPlanets.ID, value = Dist.CLIENT)
public final class SkyRenderer {
    /** In the order of the numbers in grand.fsh, and how far from its middle each one can be seen, in radians. */
    private static final CosmicEvent[] GRAND = {CosmicEvent.SUPERNOVA, CosmicEvent.GALAXY_COLLISION, CosmicEvent.MOON_IMPACT,
            CosmicEvent.STAR_COLLISION, CosmicEvent.ROGUE_GIANT, CosmicEvent.ASTEROID_STORM};
    private static final double[] GRAND_REACH = {4.0, 1.4, 1.6, 4.0, 4.0, 4.0};

    private static final double LARGE = Math.toRadians(14.0);

    private static RenderTarget copy;

    private SkyRenderer() {
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        boolean pack = ShaderPackCheck.isPackActive();
        if (event.getStage() != (pack ? RenderLevelStageEvent.Stage.AFTER_LEVEL : RenderLevelStageEvent.Stage.AFTER_SKY)) {
            return;
        }
        SkyFrame f = SkyFrame.current();
        if (f == null || isHidden(event.getCamera())) {
            return;
        }
        // With a shader pack the pose no longer holds the turn of the camera at the end of the picture.
        Matrix4f view = pack
                ? new Matrix4f().rotateZ((float) Math.toRadians(CameraShake.roll())).rotateX((float) Math.toRadians(event.getCamera().getXRot())).rotateY((float) Math.toRadians(event.getCamera().getYRot() + 180.0F))
                : new Matrix4f(event.getPoseStack().last().pose());
        View looking = View.of(view, event.getProjectionMatrix());
        if (f.horizon && !looking.sees(new Vector3f(0.0F, 1.0F, 0.0F), Math.PI / 2.0 + 0.07)) {
            // Nothing but ground in the picture.
            return;
        }
        Matrix4f viewProjection = new Matrix4f(event.getProjectionMatrix()).mul(view);
        PoseStack modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        modelView.setIdentity();
        modelView.mulPoseMatrix(view);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableBlend();
        // Set here and not in the shader files: a mode of our own there would confuse the remembered state of vanilla shaders.
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        if (pack) {
            // Only pixels that nothing in the world has covered.
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GlConst.GL_LEQUAL);
        } else {
            RenderSystem.disableDepthTest();
        }
        try {
            draw(f, event.getPartialTick(), viewProjection, new Matrix4f(viewProjection).invert(), event.getProjectionMatrix(), event.getCamera(), looking, !pack);
        } finally {
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            modelView.popPose();
            RenderSystem.applyModelViewMatrix();
        }
    }

    private static boolean isHidden(Camera camera) {
        FogType fluid = camera.getFluidInCamera();
        return fluid == FogType.LAVA || fluid == FogType.POWDER_SNOW
                || camera.getEntity() instanceof LivingEntity living
                && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS));
    }

    private static void draw(SkyFrame f, float partialTick, Matrix4f viewProjection, Matrix4f inverse, Matrix4f projection, Camera camera, View view, boolean canBend) {
        Minecraft minecraft = Minecraft.getInstance();
        float pixel = (float) (2.0 / Math.abs(projection.m11()) / minecraft.getMainRenderTarget().height);
        float[] fog = RenderSystem.getShaderFogColor().clone();
        float fogEnd = RenderSystem.getShaderFogEnd();
        Vec3 color = minecraft.level.getSkyColor(camera.getPosition(), partialTick);
        Vector3f sky = f.horizon ? new Vector3f((float) color.x, (float) color.y, (float) color.z) : new Vector3f(fog[0], fog[1], fog[2]).mul(0.4F);
        Shared shared = new Shared(f, inverse, viewProjection, sky, new Vector3f(fog[0], fog[1], fog[2]), fogEnd, pixel, view);
        canBend &= ClientConfig.DISTORTION.get();

        float lens = f.strength(CosmicEvent.GRAVITATIONAL_LENS) * f.night();
        if (canBend && lens > 0.0F && f.finale < 0.0) {
            bend(shared, lens, 0.0F, 0.0F);
        }
        cosmos(shared);
        OrbRenderer.drawSolarEclipse(f, partialTick, sky);
        OrbRenderer.drawMoon(f, partialTick, pixel, sky);
        OrbRenderer.drawAlignment(f, partialTick, pixel, sky);
        grand(shared, partialTick);
        flying(f, partialTick, false);
        planets(shared, partialTick);
        flying(f, partialTick, true);
        if (f.finale >= 0.0) {
            finale(shared);
        }
        float distortion = f.withStorm(CosmicEvent.ATMOSPHERIC_DISTORTION, 0.55F);
        float waves = f.strength(CosmicEvent.RADIATION_WAVES);
        if (canBend && distortion + waves > 0.0F) {
            bend(shared, 0.0F, distortion, waves);
        }
    }

    /** The middle of the picture and the angle from there to its corners. */
    private record View(Vector3f forward, double corner) {
        static View of(Matrix4f view, Matrix4f projection) {
            double x = 1.0 / projection.m00();
            double y = 1.0 / projection.m11();
            // Some room for a view that bobs or is bent by an effect.
            return new View(new Vector3f(-view.m02(), -view.m12(), -view.m22()).normalize(), Math.atan(Math.sqrt(x * x + y * y)) + 0.12);
        }

        boolean sees(Vector3f direction, double reach) {
            return Math.acos(Math.max(-1.0, Math.min(1.0, forward.dot(direction)))) < corner + reach;
        }
    }

    /** What several shaders need. */
    private record Shared(SkyFrame f, Matrix4f inverse, Matrix4f viewProjection, Vector3f sky, Vector3f fog, float fogEnd, float pixel, View view) {
        void apply(ShaderInstance s) {
            s.safeGetUniform("InvViewProj").set(inverse);
            s.safeGetUniform("ViewProj").set(viewProjection);
            s.safeGetUniform("DirA").set(Sprites.f(f.planets.a()));
            s.safeGetUniform("DirB").set(Sprites.f(f.planets.b()));
            s.safeGetUniform("Radius").set((float) Math.sin(f.planets.radiusA()), (float) Math.sin(f.planets.radiusB()));
            s.safeGetUniform("Time").set((float) f.seconds);
            s.safeGetUniform("Horizon").set(f.horizon ? 1.0F : 0.0F);
        }
    }

    private static void cosmos(Shared shared) {
        SkyFrame f = shared.f;
        ShaderInstance s = SkyShaders.cosmos;
        float aurora = f.withStorm(CosmicEvent.AURORA_STORM, 1.0F) * f.clear * (0.65F + 0.35F * (float) Smooth.clamp(f.day / 100.0));
        float wind = f.withStorm(CosmicEvent.SOLAR_WIND, 0.8F) * f.clear;
        float glare = f.finale >= 0.0 ? 0.0F : f.withStorm(CosmicEvent.PLANETARY_GLARE, 0.5F) * f.clear * (0.45F + 0.55F * (float) Smooth.step(20.0, 80.0, f.day));
        float waves = f.strength(CosmicEvent.RADIATION_WAVES) * f.clear * (1.0F - 0.5F * f.daylight);
        float dust = f.withStorm(CosmicEvent.COSMIC_DUST, 0.7F) * f.clear * (1.0F - 0.6F * f.daylight);
        if (s == null || aurora + wind + glare + waves + dust <= 0.0F) {
            return;
        }
        shared.apply(s);
        s.safeGetUniform("Aurora").set(aurora, wind, 0.5F - 0.5F * (float) Math.cos(f.seconds * 0.03), (float) ClientConfig.QUALITY.get().steps());
        s.safeGetUniform("Extra").set(glare, waves, dust, f.daylight);
        SoftLayer.paint(ClientConfig.QUALITY.get().light(), s);
    }

    private static void planets(Shared shared, float partialTick) {
        SkyFrame f = shared.f;
        ShaderInstance s = SkyShaders.planets;
        double dissolved = f.finale < 0.0 ? 0.0 : FinaleTimeline.dissolve(f.finale);
        if (s == null || dissolved >= 1.0) {
            return;
        }
        // The halo of a planet ends six times its width away from the rim.
        if (!shared.view.sees(Sprites.f(f.planets.a()), f.planets.radiusA() * 3.6 + 0.05) && !shared.view.sees(Sprites.f(f.planets.b()), f.planets.radiusB() * 3.6 + 0.05)) {
            return;
        }
        boolean low = ClientConfig.QUALITY.get() == ClientConfig.Quality.LOW;
        // Small planets are cheap and need every pixel; huge ones fill the screen and lose nothing.
        double size = f.planets.radiusA() < LARGE || ClientConfig.QUALITY.get() == ClientConfig.Quality.HIGH ? 1.0 : low ? 0.55 : 0.8;
        shared.apply(s);
        RenderSystem.setShaderTexture(0, SurfaceMap.id(SurfaceMap.BLUE_WORLD));
        RenderSystem.setShaderTexture(1, SurfaceMap.id(SurfaceMap.BURNING_WORLD));
        RenderSystem.setShaderTexture(2, SurfaceMap.id(SurfaceMap.CLOUDS));
        Vector3f a = Sprites.f(f.planets.a());
        Vector3f b = Sprites.f(f.planets.b());
        s.safeGetUniform("LightA").set(OrbRenderer.lightFor(f, a));
        s.safeGetUniform("LightB").set(OrbRenderer.lightFor(f, b));
        s.safeGetUniform("SkyColor").set(shared.sky);
        s.safeGetUniform("FogTint").set(shared.fog);
        s.safeGetUniform("FogEnd").set(shared.fogEnd);
        s.safeGetUniform("PixelSize").set(shared.pixel / (float) size);
        float blood = f.strength(CosmicEvent.BLOOD_SKY);
        float glare = f.withStorm(CosmicEvent.PLANETARY_GLARE, 0.6F);
        float detail = (float) Smooth.step(20.0, 75.0, f.day) * (low ? 0.45F : 1.0F);
        s.safeGetUniform("Look").set(f.daylight, (float) Smooth.step(9.0, 34.0, f.day), f.clear, detail);
        float air = (float) (0.30 + 0.70 * Smooth.step(28.0, 50.0, f.day));
        float dot = (float) (1.0 - Smooth.step(8.0, 24.0, f.day));
        s.safeGetUniform("Air").set(air + 0.5F * blood + 0.4F * glare, 0.45F + 0.75F * (float) Smooth.step(35.0, 90.0, f.day) + 0.9F * blood + 1.1F * glare,
                dot, 1.0F + 0.25F * blood);
        float storm = (float) Smooth.step(45.0, 95.0, f.day);
        ActiveEvent pieces = f.active(CosmicEvent.PLANETARY_FRAGMENTATION);
        float cracks = f.strength(CosmicEvent.PLANETARY_FRAGMENTATION);
        boolean blue = pieces != null && MeteorField.isBlueBreaking(pieces);
        s.safeGetUniform("Act").set(storm, storm, blue ? cracks : 0.0F, blue ? 0.0F : cracks);
        double t = f.finale;
        s.safeGetUniform("Clash").set(t < 0.0 ? 0.0F : (float) FinaleTimeline.overlap(t),
                t < 0.0 ? 0.0F : (float) FinaleTimeline.glow(t), t < 0.0 ? 0.0F : (float) FinaleTimeline.melt(t), (float) dissolved);
        ActiveEvent flare = f.active(CosmicEvent.GIANT_SOLAR_FLARE);
        if (flare == null) {
            s.safeGetUniform("Flare").set(0.0F, 0.0F, 0.0F, 0.0F);
        } else {
            Sprites.Frame frame = Sprites.Frame.of(b);
            double turn = Math.PI * (0.15 + 0.7 * ((flare.seed() >>> 8 & 1023L) / 1023.0));
            Vector3f place = new Vector3f(frame.right()).mul((float) Math.cos(turn)).add(new Vector3f(frame.up()).mul((float) Math.sin(turn)))
                    .sub(new Vector3f(b).mul(0.22F)).normalize();
            s.safeGetUniform("Flare").set(place.x, place.y, place.z, f.strength(CosmicEvent.GIANT_SOLAR_FLARE));
            s.safeGetUniform("FlareAge").set((float) SkyFrame.progress(flare, partialTick));
        }
        // Everything of a planet, its halo included, ends 2.6 times its radius from the rim. Only a giant flare shines further.
        double dots = 24.0 * shared.pixel / size;
        Area one = flare != null ? Area.ALL : Area.around(shared.viewProjection, a, reach(f.planets.radiusA(), dots));
        Area two = flare != null ? Area.ALL : Area.around(shared.viewProjection, b, reach(f.planets.radiusB(), dots));
        if (one.touches(two)) {
            one.and(two).paint(size, s);
        } else {
            one.paint(size, s);
            two.paint(size, s);
        }
    }

    private static double reach(double radius, double dots) {
        double far = 3.65 * Math.sin(radius) + dots;
        return far >= 0.95 ? Math.PI : Math.asin(far);
    }

    /** A part of the picture, from 0 to 1. At the beginning the planets are small, and nothing has to be worked out for the rest of the sky. */
    private record Area(double left, double bottom, double right, double top) {
        static final Area ALL = new Area(0.0, 0.0, 1.0, 1.0);
        private static final int CORNERS = 24;
        private static final float NEAR = 0.05F;

        static Area around(Matrix4f viewProjection, Vector3f direction, double reach) {
            if (reach > 1.1) {
                return ALL;
            }
            Sprites.Frame frame = Sprites.Frame.of(direction);
            // The corners lie a little outside, so that the circle fits in between them.
            float wide = (float) (Math.tan(reach) / Math.cos(Math.PI / CORNERS) * 1.02);
            double[] box = {1.0, 1.0, -1.0, -1.0};
            Vector4f[] corners = new Vector4f[CORNERS];
            for (int i = 0; i < CORNERS; i++) {
                double turn = Math.PI * 2.0 * i / CORNERS;
                corners[i] = viewProjection.transform(new Vector4f(new Vector3f(direction).normalize()
                        .add(new Vector3f(frame.right()).mul((float) Math.cos(turn) * wide))
                        .add(new Vector3f(frame.up()).mul((float) Math.sin(turn) * wide)).mul(100.0F), 1.0F));
            }
            // What lies behind the viewer is cut off along the edge of his field of view.
            for (int i = 0; i < CORNERS; i++) {
                Vector4f p = corners[i];
                Vector4f next = corners[(i + 1) % CORNERS];
                if (p.w >= NEAR) {
                    include(box, p);
                }
                if (p.w >= NEAR != next.w >= NEAR) {
                    include(box, new Vector4f(p).lerp(next, (NEAR - p.w) / (next.w - p.w)));
                }
            }
            return new Area(part(box[0] - 0.01), part(box[1] - 0.01), part(box[2] + 0.01), part(box[3] + 0.01));
        }

        private static void include(double[] box, Vector4f p) {
            box[0] = Math.min(box[0], p.x / p.w);
            box[1] = Math.min(box[1], p.y / p.w);
            box[2] = Math.max(box[2], p.x / p.w);
            box[3] = Math.max(box[3], p.y / p.w);
        }

        private static double part(double x) {
            return Math.max(0.0, Math.min(1.0, x * 0.5 + 0.5));
        }

        boolean touches(Area o) {
            return left < o.right && o.left < right && bottom < o.top && o.bottom < top;
        }

        Area and(Area o) {
            return new Area(Math.min(left, o.left), Math.min(bottom, o.bottom), Math.max(right, o.right), Math.max(top, o.top));
        }

        void paint(double size, ShaderInstance shader) {
            if (right > left && top > bottom) {
                SoftLayer.paint(size, shader, left, bottom, right, top);
            }
        }
    }

    /** The great events. They stand in the southern sky, opposite the planets; the moon stays where it is. */
    private static void grand(Shared shared, float partialTick) {
        SkyFrame f = shared.f;
        ShaderInstance s = SkyShaders.grand;
        ActiveEvent a = null;
        int kind = 0;
        for (; a == null && kind < GRAND.length; kind++) {
            a = f.active(GRAND[kind]);
        }
        kind--;
        if (s == null || a == null) {
            return;
        }
        boolean moon = a.event() == CosmicEvent.MOON_IMPACT;
        if (moon && !f.horizon) {
            return;
        }
        Sprites.Frame frame = moon ? OrbRenderer.moonFrame(f) : grandFrame(a);
        if (!shared.view.sees(frame.forward(), GRAND_REACH[kind])) {
            return;
        }
        shared.apply(s);
        s.safeGetUniform("Middle").set(frame.forward());
        s.safeGetUniform("SideX").set(frame.right());
        s.safeGetUniform("SideY").set(frame.up());
        s.safeGetUniform("Scene").set((float) kind, (float) SkyFrame.progress(a, partialTick), (float) (place(a) * 40.0), (float) OrbRenderer.moonRadius(f));
        s.safeGetUniform("Look").set(f.daylight, f.strength(a.event()) * f.clear, 0.0F, 0.0F);
        SoftLayer.paint(ClientConfig.QUALITY.get().scene(), s);
    }

    /** The middle of a great event in the southern sky. */
    static Sprites.Frame grandFrame(ActiveEvent a) {
        return Sprites.Frame.of(Sprites.f(PlanetPath.direction(165.0 + 30.0 * place(a), 46.0)));
    }

    private static double place(ActiveEvent a) {
        return (a.seed() >>> 5 & 1023L) / 1023.0;
    }

    private static void finale(Shared shared) {
        SkyFrame f = shared.f;
        ShaderInstance s = SkyShaders.finale;
        if (s == null) {
            return;
        }
        shared.apply(s);
        PlanetPath.Pair p = f.planets;
        Vector3d middle = p.middle();
        Vector3d axis = new Vector3d(p.b()).sub(p.a());
        axis.sub(new Vector3d(middle).mul(axis.dot(middle))).normalize();
        double t = f.finale;
        s.safeGetUniform("Middle").set(Sprites.f(middle));
        s.safeGetUniform("Axis").set(Sprites.f(axis));
        s.safeGetUniform("Size").set((float) p.radiusA());
        s.safeGetUniform("Stage").set((float) FinaleTimeline.glow(t), f.flash, (float) FinaleTimeline.wave(t), (float) FinaleTimeline.remnant(t));
        s.safeGetUniform("Mood").set((float) FinaleTimeline.turmoil(t) * (t >= 1.0 ? 0.0F : 1.0F) * (float) (1.0 - Smooth.step(0.88, 1.0, t)),
                (float) FinaleTimeline.debris(t), f.daylight, Math.max(f.clear, t < 1.0 ? 0.5F : 0.0F));
        SoftLayer.paint(ClientConfig.QUALITY.get().light(), s);
    }

    private static void flying(SkyFrame f, float partialTick, boolean front) {
        ShaderInstance s = SkyShaders.streak;
        if (s == null) {
            return;
        }
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        if (front) {
            MeteorField.drawInFront(buffer, f, partialTick);
        } else {
            MeteorField.drawBehindPlanets(buffer, f, partialTick);
        }
        BufferBuilder.RenderedBuffer built = buffer.endOrDiscardIfEmpty();
        if (built != null) {
            s.safeGetUniform("Time").set((float) f.seconds);
            s.safeGetUniform("Horizon").set(f.horizon ? 1.0F : 0.0F);
            RenderSystem.setShader(() -> s);
            BufferUploader.drawWithShader(built);
        }
    }

    /** Copies the sky and draws it again, bent. The landscape is not there yet, so it stays straight. */
    private static void bend(Shared shared, float lens, float distortion, float waves) {
        ShaderInstance s = SkyShaders.warp;
        if (s == null) {
            return;
        }
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (copy == null) {
            copy = new TextureTarget(main.width, main.height, false, Minecraft.ON_OSX);
            copy.setFilterMode(GlConst.GL_LINEAR);
        } else if (copy.width != main.width || copy.height != main.height) {
            copy.resize(main.width, main.height, Minecraft.ON_OSX);
            copy.setFilterMode(GlConst.GL_LINEAR);
        }
        GlStateManager._glBindFramebuffer(GlConst.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GlConst.GL_DRAW_FRAMEBUFFER, copy.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, main.width, main.height, GlConst.GL_COLOR_BUFFER_BIT, GlConst.GL_NEAREST);
        main.bindWrite(false);
        shared.apply(s);
        RenderSystem.setShaderTexture(0, copy.getColorTextureId());
        s.safeGetUniform("Bend").set(lens, distortion, waves, 0.0F);
        fullscreen(s);
    }

    static void fullscreen(ShaderInstance shader) {
        RenderSystem.setShader(() -> shader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        buffer.vertex(-1.0, -1.0, 0.0).endVertex();
        buffer.vertex(1.0, -1.0, 0.0).endVertex();
        buffer.vertex(1.0, 1.0, 0.0).endVertex();
        buffer.vertex(-1.0, 1.0, 0.0).endVertex();
        BufferUploader.drawWithShader(buffer.end());
    }
}
