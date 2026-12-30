package com.collidingplanets.client;

import com.collidingplanets.config.ClientConfig;
import com.collidingplanets.event.ActiveEvent;
import com.collidingplanets.event.CosmicEvent;
import com.collidingplanets.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Glowing dust sinks through the air around the player, only under the open sky. */
final class DustAround {
    private DustAround() {
    }

    static void tick(Minecraft minecraft) {
        if (!ClientConfig.PARTICLES.get() || !ClientSky.isShownIn(minecraft.level)) {
            return;
        }
        double amount = Math.max(strength(CosmicEvent.COSMIC_DUST), strength(CosmicEvent.COSMIC_SUPERSTORM) * 0.6);
        double finale = ClientSky.finale(0.0F);
        if (finale > 0.45 && finale < 1.0) {
            amount = Math.max(amount, 1.0 - (finale - 0.45) / 0.55);
        }
        if (amount <= 0.0) {
            return;
        }
        RandomSource random = minecraft.level.getRandom();
        Vec3 eye = minecraft.gameRenderer.getMainCamera().getPosition();
        for (int i = 0; i < 5; i++) {
            if (random.nextDouble() > amount) {
                continue;
            }
            Vec3 at = eye.add((random.nextDouble() - 0.5) * 28.0, random.nextDouble() * 12.0 - 3.0, (random.nextDouble() - 0.5) * 28.0);
            if (minecraft.level.canSeeSky(BlockPos.containing(at))) {
                minecraft.level.addParticle(ModParticles.COSMIC_MOTE.get(), at.x, at.y, at.z,
                        (random.nextDouble() - 0.5) * 0.02, -0.012 - random.nextDouble() * 0.014, (random.nextDouble() - 0.5) * 0.02);
            }
        }
    }

    private static double strength(CosmicEvent event) {
        ActiveEvent active = ClientSky.find(event);
        return active == null ? 0.0 : active.strength(0.0F);
    }
}
