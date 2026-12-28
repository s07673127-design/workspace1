package com.endcataclysm.client.sound;

import com.endcataclysm.EndCataclysm;
import com.endcataclysm.client.ClientEventState;
import com.endcataclysm.config.ClientConfig;
import com.endcataclysm.event.ActiveEndEvent;
import com.endcataclysm.event.EndEventType;
import com.endcataclysm.event.SupernovaTimeline;
import com.endcataclysm.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.function.Supplier;

/** Mixes all sounds of the mod and quietens vanilla music and ambience around a supernova. */
public final class SoundDirector {
    private static final EventLoopSound[] PLAYING = new EventLoopSound[Loop.values().length];
    private static float shelter = 1.0F;
    private static float appliedDuck = 1.0F;

    enum Loop {
        FOG(ModSounds.FOG_LOOP, SoundSource.AMBIENT) {
            @Override
            float level() {
                return weather(EndEventType.END_FOG) * 0.7F;
            }
        },
        RAIN(ModSounds.RAIN_LOOP, SoundSource.WEATHER) {
            @Override
            float level() {
                return weather(EndEventType.END_RAIN) * 0.75F * shelter;
            }
        },
        WIND(ModSounds.WIND_LOOP, SoundSource.WEATHER) {
            @Override
            float level() {
                return weather(EndEventType.END_WIND) * 0.85F * shelter;
            }
        },
        AURORA(ModSounds.AURORA_LOOP, SoundSource.AMBIENT) {
            @Override
            float level() {
                return weather(EndEventType.END_AURORA) * 0.55F;
            }
        },
        STORM(ModSounds.STORM_LOOP, SoundSource.WEATHER) {
            @Override
            float level() {
                return weather(EndEventType.END_STORM) * shelter;
            }
        },
        QUAKE(ModSounds.QUAKE_LOOP, SoundSource.AMBIENT) {
            @Override
            float level() {
                ActiveEndEvent event = ClientEventState.event(EndEventType.END_QUAKE);
                return event == null ? 0.0F : weather(EndEventType.END_QUAKE) * event.quakeSeverity().volume();
            }
        },
        CHARGE(ModSounds.SUPERNOVA_CHARGE, SoundSource.AMBIENT) {
            @Override
            float level() {
                float progress = ClientEventState.progress(EndEventType.SUPERNOVA, 1.0F);
                return progress >= SupernovaTimeline.BLAST ? 0.0F : weatherUnducked(EndEventType.SUPERNOVA)
                        * SupernovaTimeline.ramp(progress, 0.10F, 0.60F);
            }

            @Override
            float targetPitch() {
                float progress = ClientEventState.progress(EndEventType.SUPERNOVA, 1.0F);
                return 0.75F + 0.75F * SupernovaTimeline.ramp(progress, 0.3F, SupernovaTimeline.BLAST);
            }
        },
        AFTERMATH(ModSounds.SUPERNOVA_AFTERMATH, SoundSource.AMBIENT) {
            @Override
            float level() {
                float progress = ClientEventState.progress(EndEventType.SUPERNOVA, 1.0F);
                return weatherUnducked(EndEventType.SUPERNOVA) * 0.7F
                        * SupernovaTimeline.ramp(progress, SupernovaTimeline.BLAST + 0.02F, 0.80F)
                        * (1.0F - SupernovaTimeline.ramp(progress, 0.88F, 1.0F));
            }
        };

        private final Supplier<SoundEvent> sound;
        private final SoundSource source;

        Loop(Supplier<SoundEvent> sound, SoundSource source) {
            this.sound = sound;
            this.source = source;
        }

        abstract float level();

        float targetVolume() {
            return ClientEventState.isIdle() ? 0.0F : level() * ClientConfig.SOUND_VOLUME.get().floatValue();
        }

        float targetPitch() {
            return 1.0F;
        }
    }

    private SoundDirector() {
    }

    private static float weatherUnducked(EndEventType type) {
        return ClientEventState.intensity(type, 1.0F);
    }

    private static float weather(EndEventType type) {
        return weatherUnducked(type) * ClientEventState.ambience();
    }

    public static void tick(Minecraft minecraft) {
        if (!ClientEventState.isIdle() && minecraft.level != null && !minecraft.isPaused()) {
            updateShelter(minecraft);
            startLoops(minecraft);
            supernovaCues(minecraft);
        }
        duckVanilla(minecraft);
    }

    private static void startLoops(Minecraft minecraft) {
        // A loop the engine refused (sound muted, all channels in use) is retried twice a second, not every tick.
        if (ClientEventState.ticks() % 10 != 0) {
            return;
        }
        for (Loop loop : Loop.values()) {
            EventLoopSound playing = PLAYING[loop.ordinal()];
            if (loop.targetVolume() > 0.01F && (playing == null || !minecraft.getSoundManager().isActive(playing))) {
                playing = new EventLoopSound(loop.sound.get(), loop.source, loop);
                PLAYING[loop.ordinal()] = playing;
                minecraft.getSoundManager().play(playing);
            }
        }
    }

    /** Weather sounds muffled while there is something overhead. */
    private static void updateShelter(Minecraft minecraft) {
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        int roof = minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(camera.x), Mth.floor(camera.z));
        shelter += ((camera.y < roof ? 0.35F : 1.0F) - shelter) * 0.08F;
    }

    private static void supernovaCues(Minecraft minecraft) {
        ActiveEndEvent event = ClientEventState.event(EndEventType.SUPERNOVA);
        if (event == null) {
            return;
        }
        if (ClientEventState.passed(EndEventType.SUPERNOVA, event.duration() * SupernovaTimeline.FORMATION_START)) {
            playEverywhere(minecraft, ModSounds.SUPERNOVA_SWELL.get(), 0.6F, 0.8F);
        }
        if (ClientEventState.passed(EndEventType.SUPERNOVA, event.duration() * SupernovaTimeline.EXPANSION_START)) {
            playEverywhere(minecraft, ModSounds.SUPERNOVA_SWELL.get(), 1.0F, 1.0F);
        }
        if (ClientEventState.passed(EndEventType.SUPERNOVA, SupernovaTimeline.blastTick(event.duration()))) {
            playEverywhere(minecraft, ModSounds.SUPERNOVA_BLAST.get(), 1.0F, 1.0F);
        }
    }

    public static void playEverywhere(Minecraft minecraft, SoundEvent sound, float volume, float pitch) {
        float scaled = volume * ClientConfig.SOUND_VOLUME.get().floatValue();
        if (scaled > 0.0F) {
            minecraft.getSoundManager().play(new SimpleSoundInstance(sound.getLocation(), SoundSource.AMBIENT, scaled,
                    pitch, SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE,
                    0.0, 0.0, 0.0, true));
        }
    }

    /** Thunder arrives later and duller the farther away the bolt is. */
    public static void playThunder(double x, double y, double z) {
        Minecraft minecraft = Minecraft.getInstance();
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        float distance = (float) Math.sqrt(camera.distanceToSqr(x, camera.y, z));
        SoundEvent sound = (distance < 95.0F ? ModSounds.THUNDER : ModSounds.THUNDER_DISTANT).get();
        float volume = Mth.clamp(1.15F - distance / 420.0F, 0.25F, 1.0F) * Math.max(0.6F, shelter)
                * ClientConfig.SOUND_VOLUME.get().floatValue();
        if (volume > 0.0F) {
            SimpleSoundInstance instance = new SimpleSoundInstance(sound.getLocation(), SoundSource.WEATHER, volume,
                    0.88F + minecraft.level.random.nextFloat() * 0.2F, SoundInstance.createUnseededRandom(), false, 0,
                    SoundInstance.Attenuation.NONE, x, y, z, false);
            minecraft.getSoundManager().playDelayed(instance, (int) (distance / 12.0F));
        }
    }

    /**
     * Lowers music and ambience that other sources already started. The user's volume options are only read, never
     * changed, so nothing can be left behind if the game closes in the middle of an event.
     */
    private static void duckVanilla(Minecraft minecraft) {
        float duck = ClientEventState.isIdle() ? 1.0F : ClientEventState.ambience();
        // While ducked, newly started sounds need the factor as well, hence the periodic refresh.
        boolean refresh = duck < 1.0F && ClientEventState.ticks() % 10 == 0;
        if (Math.abs(duck - appliedDuck) < 0.01F && !refresh && !(duck == 1.0F && appliedDuck != 1.0F)) {
            return;
        }
        appliedDuck = duck;
        Map<SoundInstance, ChannelAccess.ChannelHandle> channels =
                minecraft.getSoundManager().soundEngine.instanceToChannel;
        for (Map.Entry<SoundInstance, ChannelAccess.ChannelHandle> entry : channels.entrySet()) {
            SoundInstance sound = entry.getKey();
            SoundSource source = sound.getSource();
            if ((source == SoundSource.MUSIC || source == SoundSource.AMBIENT)
                    && !sound.getLocation().getNamespace().equals(EndCataclysm.MOD_ID)) {
                float volume = Mth.clamp(sound.getVolume() * minecraft.options.getSoundSourceVolume(source), 0.0F, 1.0F)
                        * duck;
                entry.getValue().execute(channel -> channel.setVolume(volume));
            }
        }
    }
}
