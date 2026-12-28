package com.endcataclysm.client.particle;

import com.endcataclysm.registry.ModParticles;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import org.joml.Quaternionf;

/** The particle classes of the mod. */
public final class EndParticles {
    private EndParticles() {
    }

    @FunctionalInterface
    public interface Factory {
        GlowParticle create(ClientLevel level, SpriteSet sprites, double x, double y, double z,
                            double vx, double vy, double vz);
    }

    public static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites, Factory factory) {
        return (type, level, x, y, z, vx, vy, vz) -> factory.create(level, sprites, x, y, z, vx, vy, vz);
    }

    /** Large, slow veil of glowing mist. */
    public static final class Mist extends GlowParticle {
        private final float spin;

        public Mist(ClientLevel level, SpriteSet sprites, double x, double y, double z, double vx, double vy, double vz) {
            super(level, x, y, z, vx, vy, vz);
            pickSprite(sprites);
            lifetime = 110 + random.nextInt(90);
            quadSize = between(2.2F, 5.0F);
            fadeInTicks = 45.0F;
            fadeOutTicks = 55.0F;
            nearFade = 5.0F;
            brightness = between(0.10F, 0.20F);
            float hue = random.nextFloat();
            tint(0.55F + 0.2F * hue, 0.25F + 0.1F * hue, 0.95F);
            roll = oRoll = random.nextFloat() * Mth.TWO_PI;
            spin = between(-0.004F, 0.004F);
        }

        @Override
        public void tick() {
            super.tick();
            oRoll = roll;
            roll += spin;
        }

        @Override
        public boolean shouldCull() {
            return false;
        }
    }

    /** Falling streak of energy. The impact point is known at birth, so no per-tick collision test is needed. */
    public static final class Rain extends StreakParticle {
        private final double groundY;

        public Rain(ClientLevel level, SpriteSet sprites, double x, double y, double z, double vx, double vy, double vz) {
            super(level, x, y, z, vx, vy, vz);
            pickSprite(sprites);
            lifetime = 55;
            quadSize = between(0.035F, 0.06F);
            length = between(0.9F, 1.7F);
            fadeInTicks = 4.0F;
            brightness = between(0.45F, 0.9F);
            float hue = random.nextFloat();
            tint(0.62F + 0.3F * hue, 0.35F + 0.15F * hue, 1.0F);
            groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        }

        @Override
        public void tick() {
            super.tick();
            if (y + yd <= groundY && groundY > level.getMinBuildHeight()) {
                remove();
                if (random.nextInt(3) != 0) {
                    level.addParticle(ModParticles.RAIN_SPLASH.get(), x, groundY + 0.03, z, 0.0, 0.0, 0.0);
                }
            }
        }
    }

    /** Ring of light spreading flat on the ground where a rain streak lands. */
    public static final class Splash extends GlowParticle {
        public Splash(ClientLevel level, SpriteSet sprites, double x, double y, double z, double vx, double vy, double vz) {
            super(level, x, y, z, 0.0, 0.0, 0.0);
            pickSprite(sprites);
            lifetime = 9 + random.nextInt(4);
            quadSize = between(0.14F, 0.26F);
            fadeInTicks = 1.0F;
            fadeOutTicks = 9.0F;
            brightness = 0.7F;
            tint(0.75F, 0.42F, 1.0F);
        }

        @Override
        public float getQuadSize(float partialTick) {
            return quadSize * (0.25F + 0.75F * Mth.sqrt((age + partialTick) / lifetime));
        }

        @Override
        protected void orient(Quaternionf rotation, Camera camera, float partialTick) {
            rotation.rotationX(Mth.HALF_PI);
        }
    }

    /** Long, thin wisp carried by the wind with a gentle weave. */
    public static final class Wind extends StreakParticle {
        private final float phase;
        private final double baseY;

        public Wind(ClientLevel level, SpriteSet sprites, double x, double y, double z, double vx, double vy, double vz) {
            super(level, x, y, z, vx, vy, vz);
            pickSprite(sprites);
            lifetime = 34 + random.nextInt(22);
            quadSize = between(0.03F, 0.09F);
            length = between(2.2F, 5.5F);
            fadeInTicks = 12.0F;
            fadeOutTicks = 14.0F;
            nearFade = 2.0F;
            brightness = between(0.22F, 0.5F);
            float hue = random.nextFloat();
            tint(0.66F + 0.2F * hue, 0.55F + 0.2F * hue, 1.0F);
            phase = random.nextFloat() * Mth.TWO_PI;
            baseY = vy;
        }

        @Override
        public void tick() {
            super.tick();
            yd = baseY + 0.055 * Mth.sin(phase + age * 0.21F);
        }
    }

    /** Small floating spark that wanders and pulses. */
    public static final class Mote extends GlowParticle {
        private final float phase;

        public Mote(ClientLevel level, SpriteSet sprites, double x, double y, double z, double vx, double vy, double vz) {
            super(level, x, y, z, vx, vy, vz);
            pickSprite(sprites);
            lifetime = 45 + random.nextInt(50);
            quadSize = between(0.05F, 0.13F);
            friction = 0.96F;
            fadeInTicks = 10.0F;
            fadeOutTicks = 25.0F;
            float hue = random.nextFloat();
            tint(0.7F + 0.3F * hue, 0.35F + 0.15F * hue, 1.0F);
            phase = random.nextFloat() * Mth.TWO_PI;
        }

        @Override
        public void tick() {
            super.tick();
            float t = age * 0.09F + phase;
            xd += Mth.sin(t) * 0.0011;
            zd += Mth.cos(t * 1.2F) * 0.0011;
            yd += 0.0007;
        }

        @Override
        protected float glow(float partialTick) {
            return super.glow(partialTick) * (0.75F + 0.25F * Mth.sin((age + partialTick) * 0.35F + phase));
        }
    }

    /** Short electric discharge, animated over four frames. */
    public static final class Arc extends GlowParticle {
        private final SpriteSet sprites;

        public Arc(ClientLevel level, SpriteSet sprites, double x, double y, double z, double vx, double vy, double vz) {
            super(level, x, y, z, 0.0, 0.0, 0.0);
            this.sprites = sprites;
            lifetime = 7 + random.nextInt(5);
            setSpriteFromAge(sprites);
            quadSize = between(0.5F, 1.2F);
            fadeInTicks = 1.0F;
            fadeOutTicks = 5.0F;
            roll = oRoll = random.nextFloat() * Mth.TWO_PI;
            tint(0.85F, 0.6F, 1.0F);
        }

        @Override
        public void tick() {
            super.tick();
            if (isAlive()) {
                setSpriteFromAge(sprites);
            }
        }
    }

    /** Glowing grain thrown up from the ground by an earthquake; it slows, then sinks and fades. */
    public static final class Ember extends GlowParticle {
        public Ember(ClientLevel level, SpriteSet sprites, double x, double y, double z, double vx, double vy, double vz) {
            super(level, x, y, z, vx, vy, vz);
            pickSprite(sprites);
            lifetime = 28 + random.nextInt(32);
            quadSize = between(0.08F, 0.22F);
            gravity = 0.16F;
            friction = 0.95F;
            fadeInTicks = 3.0F;
            fadeOutTicks = 18.0F;
            float hue = random.nextFloat();
            tint(0.72F + 0.28F * hue, 0.25F + 0.2F * hue, 1.0F - 0.1F * hue);
        }
    }

    /** Twinkling four-pointed star used by the supernova. */
    public static final class StarDust extends GlowParticle {
        private final float phase;
        private final float spin;

        public StarDust(ClientLevel level, SpriteSet sprites, double x, double y, double z, double vx, double vy, double vz) {
            super(level, x, y, z, vx, vy, vz);
            pickSprite(sprites);
            lifetime = 60 + random.nextInt(70);
            quadSize = between(0.10F, 0.28F);
            friction = 0.975F;
            fadeInTicks = 8.0F;
            fadeOutTicks = 35.0F;
            float hue = random.nextFloat();
            tint(1.0F - 0.3F * hue, 0.45F + 0.2F * random.nextFloat(), 0.85F + 0.15F * hue);
            phase = random.nextFloat() * Mth.TWO_PI;
            spin = between(-0.03F, 0.03F);
        }

        @Override
        public void tick() {
            super.tick();
            oRoll = roll;
            roll += spin;
        }

        @Override
        protected float glow(float partialTick) {
            return super.glow(partialTick) * (0.6F + 0.4F * Mth.sin((age + partialTick) * 0.5F + phase));
        }
    }
}
