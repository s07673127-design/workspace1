package com.collidingplanets.client.particle;

import com.collidingplanets.CollidingPlanets;
import com.collidingplanets.registry.ModParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A speck of glowing dust. */
public final class CosmicMote extends TextureSheetParticle {
    private final float phase;

    private CosmicMote(ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
        super(level, x, y, z);
        xd = dx;
        yd = dy;
        zd = dz;
        lifetime = 90 + random.nextInt(90);
        quadSize = 0.025F + random.nextFloat() * 0.045F;
        phase = random.nextFloat() * Mth.TWO_PI;
        hasPhysics = false;
        float warm = random.nextFloat();
        setColor(Mth.lerp(warm, 0.55F, 1.0F), Mth.lerp(warm, 0.78F, 0.80F), Mth.lerp(warm, 1.0F, 0.50F));
        alpha = 0.0F;
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        move(xd + Math.sin(age * 0.05 + phase) * 0.004, yd, zd + Math.cos(age * 0.05 + phase) * 0.004);
        float life = (float) age / lifetime;
        alpha = Mth.sin(life * Mth.PI) * (0.65F + 0.35F * Mth.sin(age * 0.23F + phase));
    }

    @Override
    protected int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Mod.EventBusSubscriber(modid = CollidingPlanets.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Registration {
        private Registration() {
        }

        @SubscribeEvent
        public static void register(RegisterParticleProvidersEvent event) {
            event.registerSpriteSet(ModParticles.COSMIC_MOTE.get(), (SpriteSet sprites) -> (type, level, x, y, z, dx, dy, dz) -> {
                CosmicMote mote = new CosmicMote(level, x, y, z, dx, dy, dz);
                mote.pickSprite(sprites);
                return mote;
            });
        }
    }
}
