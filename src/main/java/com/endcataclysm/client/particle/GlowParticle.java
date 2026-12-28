package com.endcataclysm.client.particle;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Base of all particles of this mod: a glowing sprite with soft fade in and out, and no collision checks. */
public abstract class GlowParticle extends TextureSheetParticle {
    /** Reused for every quad; particles are only rendered on the render thread. */
    private static final Vector3f[] CORNERS = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
    private static final Quaternionf ROTATION = new Quaternionf();

    protected float brightness = 1.0F;
    protected float fadeInTicks = 5.0F;
    protected float fadeOutTicks = 10.0F;
    /** Particles closer than this to the camera dissolve instead of filling the screen. */
    protected float nearFade = 0.6F;

    protected GlowParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
        super(level, x, y, z);
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.hasPhysics = false;
        this.gravity = 0.0F;
        this.friction = 1.0F;
    }

    protected void tint(float r, float g, float b) {
        setColor(r, g, b);
    }

    protected float between(float min, float max) {
        return min + random.nextFloat() * (max - min);
    }

    protected float glow(float partialTick) {
        float time = age + partialTick;
        return brightness * Mth.clamp(time / fadeInTicks, 0.0F, 1.0F)
                * Mth.clamp((lifetime - time) / fadeOutTicks, 0.0F, 1.0F);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return GlowRenderType.INSTANCE;
    }

    @Override
    public void render(VertexConsumer consumer, Camera camera, float partialTick) {
        Vec3 origin = camera.getPosition();
        float px = (float) (Mth.lerp(partialTick, xo, x) - origin.x);
        float py = (float) (Mth.lerp(partialTick, yo, y) - origin.y);
        float pz = (float) (Mth.lerp(partialTick, zo, z) - origin.z);
        float light = glow(partialTick) * distanceFade(px, py, pz);
        if (light < 0.004F) {
            return;
        }
        float size = getQuadSize(partialTick);
        CORNERS[0].set(-size, -size, 0.0F);
        CORNERS[1].set(-size, size, 0.0F);
        CORNERS[2].set(size, size, 0.0F);
        CORNERS[3].set(size, -size, 0.0F);
        orient(ROTATION, camera, partialTick);
        for (Vector3f corner : CORNERS) {
            corner.rotate(ROTATION).add(px, py, pz);
        }
        emit(consumer, CORNERS, light);
    }

    protected void orient(Quaternionf rotation, Camera camera, float partialTick) {
        rotation.set(camera.rotation());
        if (roll != 0.0F || oRoll != 0.0F) {
            rotation.rotateZ(Mth.lerp(partialTick, oRoll, roll));
        }
    }

    protected final void emit(VertexConsumer consumer, Vector3f[] corners, float light) {
        float r = rCol * light;
        float g = gCol * light;
        float b = bCol * light;
        float u0 = getU0();
        float u1 = getU1();
        float v0 = getV0();
        float v1 = getV1();
        consumer.vertex(corners[0].x, corners[0].y, corners[0].z).uv(u1, v1).color(r, g, b, 1.0F).endVertex();
        consumer.vertex(corners[1].x, corners[1].y, corners[1].z).uv(u1, v0).color(r, g, b, 1.0F).endVertex();
        consumer.vertex(corners[2].x, corners[2].y, corners[2].z).uv(u0, v0).color(r, g, b, 1.0F).endVertex();
        consumer.vertex(corners[3].x, corners[3].y, corners[3].z).uv(u0, v1).color(r, g, b, 1.0F).endVertex();
    }

    /** Dissolves the particle into fog and, very close up, in front of the lens. */
    protected final float distanceFade(float px, float py, float pz) {
        float distance = Mth.sqrt(px * px + py * py + pz * pz);
        float start = RenderSystem.getShaderFogStart();
        float end = RenderSystem.getShaderFogEnd();
        float fog = end > start ? Mth.clamp((end - distance) / (end - start), 0.0F, 1.0F) : 1.0F;
        return fog * Mth.clamp((distance - 0.25F) / nearFade, 0.0F, 1.0F);
    }
}
