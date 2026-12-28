package com.endcataclysm.client.sound;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** Seamless ambience loop whose loudness follows an event. It ends itself once silent. */
final class EventLoopSound extends AbstractTickableSoundInstance {
    private final SoundDirector.Loop loop;

    EventLoopSound(SoundEvent sound, SoundSource source, SoundDirector.Loop loop) {
        super(sound, source, SoundInstance.createUnseededRandom());
        this.loop = loop;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.0F;
        this.relative = true;
        this.attenuation = Attenuation.NONE;
    }

    @Override
    public void tick() {
        float target = loop.targetVolume();
        volume += (target - volume) * 0.12F;
        pitch = loop.targetPitch();
        if (target <= 0.0F && volume < 0.004F) {
            stop();
        }
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
