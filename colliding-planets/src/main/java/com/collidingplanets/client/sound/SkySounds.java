package com.collidingplanets.client.sound;

import com.collidingplanets.client.ClientSky;
import com.collidingplanets.client.SkyFrame;
import com.collidingplanets.client.render.Fireball;
import com.collidingplanets.config.ClientConfig;
import com.collidingplanets.event.ActiveEvent;
import com.collidingplanets.event.CosmicEvent;
import com.collidingplanets.registry.ModSounds;
import com.collidingplanets.sky.FinaleTimeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.util.HashMap;
import java.util.Map;
import java.util.function.DoubleSupplier;

/** Starts, fades and ends the sounds of the sky. They come from everywhere and have no place in the world. */
public final class SkySounds {
    private static final Map<SoundEvent, Loop> LOOPS = new HashMap<>();
    private static double lastFinale = -1.0;
    private static double lastFireball;

    private SkySounds() {
    }

    public static void tick() {
        boolean shown = ClientSky.isShownIn(Minecraft.getInstance().level) && ClientConfig.VOLUME.get() > 0.0;
        LOOPS.values().removeIf(l -> l.isStopped() || !Minecraft.getInstance().getSoundManager().isActive(l) && l.age > 20);
        SkyFrame f = SkyFrame.current();
        if (!shown || f == null) {
            return;
        }
        double finale = ClientSky.finale(0.0F);
        loop(ModSounds.COSMOS.get(), () -> SkyFrame.current() == null ? 0.0
                : (0.05 + 0.30 * Math.min(1.0, SkyFrame.current().day / 100.0)) * (ClientSky.finale(0.0F) >= 0.0 ? 0.3 : 1.0));
        for (CosmicEvent e : CosmicEvent.values()) {
            if (ClientSky.find(e) != null) {
                loop(ModSounds.of(e), () -> {
                    ActiveEvent a = ClientSky.find(e);
                    return a == null ? 0.0 : a.strength(0.0F) * (e == CosmicEvent.CLOSE_MOON ? 0.18 : 0.7);
                });
            }
        }
        if (finale >= 0.0 && finale < 0.6) {
            loop(ModSounds.APPROACH.get(), () -> {
                double t = ClientSky.finale(0.0F);
                return t < 0.0 ? 0.0 : Math.min(1.0, t / FinaleTimeline.CONTACT) * (1.0 - FinaleTimeline.dissolve(t));
            });
        }
        if (finale >= 0.5) {
            loop(ModSounds.AFTERGLOW.get(), () -> {
                double t = ClientSky.finale(0.0F);
                return t < 0.0 ? 0.0 : FinaleTimeline.remnant(t) * (t < 1.0 ? 0.8 : 0.22);
            });
        }
        // A jump over a moment, for example when joining later, stays silent.
        if (crossed(lastFinale, finale, FinaleTimeline.CONTACT - 0.01)) {
            once(ModSounds.CONTACT.get(), 1.0F);
        }
        if (crossed(lastFinale, finale, FinaleTimeline.BLAST - 0.01)) {
            once(ModSounds.BLAST.get(), 1.0F);
        }
        lastFinale = finale;
        ActiveEvent ball = ClientSky.find(CosmicEvent.METEOR_FIREBALL);
        double now = ball == null ? 0.0 : SkyFrame.progress(ball, 0.0F);
        if (crossed(lastFireball, now, Fireball.BOOM)) {
            once(ModSounds.FIREBALL_BOOM.get(), 0.9F);
        }
        lastFireball = now;
    }

    public static void reset() {
        LOOPS.values().forEach(Loop::end);
        LOOPS.clear();
        lastFinale = -1.0;
        lastFireball = 0.0;
    }

    private static boolean crossed(double before, double now, double moment) {
        return before < moment && now >= moment && now - before < 0.1;
    }

    private static void loop(SoundEvent sound, DoubleSupplier volume) {
        if (!LOOPS.containsKey(sound)) {
            Loop loop = new Loop(sound, volume);
            LOOPS.put(sound, loop);
            Minecraft.getInstance().getSoundManager().play(loop);
        }
    }

    private static void once(SoundEvent sound, float volume) {
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(sound.getLocation(), SoundSource.AMBIENT,
                volume * ClientConfig.VOLUME.get().floatValue(), 1.0F, SoundInstance.createUnseededRandom(), false, 0,
                SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true));
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        private final DoubleSupplier wanted;
        private int age;
        private int silent;

        private Loop(SoundEvent sound, DoubleSupplier wanted) {
            super(sound, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            this.wanted = wanted;
            looping = true;
            delay = 0;
            volume = 0.001F;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        @Override
        public void tick() {
            age++;
            boolean shown = ClientSky.isShownIn(Minecraft.getInstance().level);
            float target = shown ? (float) wanted.getAsDouble() * ClientConfig.VOLUME.get().floatValue() : 0.0F;
            volume += (target - volume) * 0.08F;
            silent = target <= 0.0F && volume < 0.004F ? silent + 1 : 0;
            if (silent > 40) {
                stop();
            }
        }

        private void end() {
            stop();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }
    }
}
