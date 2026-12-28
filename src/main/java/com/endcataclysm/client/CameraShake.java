package com.endcataclysm.client;

import com.endcataclysm.client.render.LightningRenderer;
import com.endcataclysm.config.ClientConfig;
import com.endcataclysm.event.ActiveEndEvent;
import com.endcataclysm.event.EndEventType;
import com.endcataclysm.event.SupernovaTimeline;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.ViewportEvent;

/** Moves only the rendered camera. The player's aim, position and hit results stay untouched. */
public final class CameraShake {
    private CameraShake() {
    }

    public static void apply(ViewportEvent.ComputeCameraAngles event) {
        float partialTick = (float) event.getPartialTick();
        float strength = strength(partialTick) * ClientConfig.CAMERA_SHAKE.get().floatValue();
        if (strength < 0.002F) {
            return;
        }
        float time = ClientEventState.time(partialTick);
        // Slow sway (the ground heaving) plus a faint high-frequency vibration.
        float yaw = wave(time, 0.83F, 1.37F, 2.11F, 0.0F) * 1.1F + Mth.sin(time * 5.3F) * 0.10F;
        float pitch = wave(time, 0.97F, 1.61F, 2.43F, 2.1F) * 1.3F + Mth.sin(time * 6.1F + 1.0F) * 0.13F;
        float roll = wave(time, 0.61F, 1.13F, 1.87F, 4.2F) * 1.7F;
        event.setYaw(event.getYaw() + yaw * strength);
        event.setPitch(event.getPitch() + pitch * strength);
        event.setRoll(event.getRoll() + roll * strength);
    }

    private static float strength(float partialTick) {
        float strength = LightningRenderer.nearbyFlash(partialTick) * 0.18F;

        ActiveEndEvent quake = ClientEventState.event(EndEventType.END_QUAKE);
        if (quake != null) {
            float age = ClientEventState.age(EndEventType.END_QUAKE, partialTick);
            float surge = 0.68F + 0.32F * Mth.sin(age * 0.075F) * Mth.sin(age * 0.031F + 1.3F);
            strength += ClientEventState.intensity(EndEventType.END_QUAKE, partialTick)
                    * quake.quakeSeverity().shake() * surge;
        }

        ActiveEndEvent nova = ClientEventState.event(EndEventType.SUPERNOVA);
        if (nova != null) {
            float sinceBlast = ClientEventState.age(EndEventType.SUPERNOVA, partialTick)
                    - SupernovaTimeline.blastTick(nova.duration());
            float progress = ClientEventState.progress(EndEventType.SUPERNOVA, partialTick);
            float charge = 0.12F * SupernovaTimeline.ramp(progress, 0.55F, SupernovaTimeline.BLAST);
            float blast = sinceBlast < 0.0F ? charge
                    : Math.max(charge * (1.0F - sinceBlast / 40.0F), SupernovaTimeline.flash(sinceBlast * 0.6F) * 0.6F);
            strength += blast * ClientEventState.intensity(EndEventType.SUPERNOVA, partialTick);
        }
        return strength;
    }

    private static float wave(float time, float f1, float f2, float f3, float offset) {
        return Mth.sin(time * f1 + offset) * 0.5F + Mth.sin(time * f2 + offset * 1.7F) * 0.32F
                + Mth.sin(time * f3 + offset * 2.3F) * 0.18F;
    }
}
