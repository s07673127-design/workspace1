package com.netherweather.client.sound;

import com.netherweather.client.ClientWeather;
import com.netherweather.client.StormEvents;
import com.netherweather.config.ClientConfig;
import com.netherweather.registry.ModSounds;
import com.netherweather.weather.WeatherZone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Seamless ambience loops that follow wind and storm, and the rumble after a flash. */
public final class WeatherSounds {
    private final Loop[] loops = new Loop[WeatherZone.COUNT + 1];

    private static SoundEvent stormSound(int zone) {
        return switch (WeatherZone.byIndex(zone)) {
            case EMBER -> ModSounds.EMBER_STORM.get();
            case CRIMSON, WARPED -> ModSounds.SPORE_STORM.get();
            case SOUL -> ModSounds.SOUL_STORM.get();
            case ASH -> ModSounds.ASH_STORM.get();
        };
    }

    public void tick(Minecraft minecraft, ClientWeather weather) {
        float master = ClientConfig.SOUND_VOLUME.get().floatValue() * (1.0F - 0.6F * weather.shelter(1.0F));
        float speed = 0.0F;
        float gust = 0.0F;
        for (int zone = 0; zone < WeatherZone.COUNT; zone++) {
            float share = weather.share(zone, 1.0F);
            speed += share * Mth.sqrt(weather.windX(zone) * weather.windX(zone) + weather.windZ(zone) * weather.windZ(zone));
            gust += share * weather.gust(zone);
            float storm = share * ClientWeather.storminess(weather.intensity(zone));
            float pitch = WeatherZone.byIndex(zone) == WeatherZone.WARPED ? 1.22F : 1.0F;
            update(minecraft, zone, storm * (0.75F + 0.25F * weather.gust(zone)) * master, pitch);
        }
        update(minecraft, WeatherZone.COUNT, Mth.clamp((speed - 0.02F) * 1.9F, 0.0F, 0.85F) * master, 0.85F + 0.3F * gust);
    }

    private void update(Minecraft minecraft, int index, float volume, float pitch) {
        Loop loop = loops[index];
        if (loop != null) {
            loop.target = volume;
            loop.targetPitch = pitch;
        }
        // A loop the engine refused, for example while muted, is retried twice a second.
        if (volume > 0.015F && minecraft.level.getGameTime() % 10 == 0
                && (loop == null || !minecraft.getSoundManager().isActive(loop))) {
            loop = new Loop(index == WeatherZone.COUNT ? ModSounds.WIND.get() : stormSound(index), volume, pitch);
            loops[index] = loop;
            minecraft.getSoundManager().play(loop);
        }
    }

    public void stop() {
        for (Loop loop : loops) {
            if (loop != null) {
                loop.target = 0.0F;
            }
        }
    }

    public void rumble(Minecraft minecraft, StormEvents.Flash flash, Vec3 camera) {
        double distance = camera.distanceTo(new Vec3(flash.x(), flash.y(), flash.z()));
        float volume = flash.power() * (float) Mth.clamp(1.1 - distance / 130.0, 0.12, 1.0)
                * ClientConfig.SOUND_VOLUME.get().floatValue();
        if (volume > 0.0F) {
            minecraft.getSoundManager().playDelayed(new SimpleSoundInstance(ModSounds.RUMBLE.get().getLocation(),
                    SoundSource.WEATHER, volume, 0.8F + minecraft.level.random.nextFloat() * 0.35F,
                    SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE,
                    flash.x(), flash.y(), flash.z(), false), 2 + (int) (distance / 9.0));
        }
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        private float target;
        private float targetPitch;

        private Loop(SoundEvent sound, float target, float pitch) {
            super(sound, SoundSource.WEATHER, SoundInstance.createUnseededRandom());
            this.target = target;
            this.targetPitch = pitch;
            this.pitch = pitch;
            this.volume = 0.0F;
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
        }

        @Override
        public void tick() {
            volume += (target - volume) * 0.08F;
            pitch += (targetPitch - pitch) * 0.08F;
            if (target <= 0.0F && volume < 0.004F) {
                stop();
            }
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }
    }
}
