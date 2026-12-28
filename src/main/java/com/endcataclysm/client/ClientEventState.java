package com.endcataclysm.client;

import com.endcataclysm.client.render.LightningRenderer;
import com.endcataclysm.client.render.QuakeWaveRenderer;
import com.endcataclysm.config.ClientConfig;
import com.endcataclysm.event.ActiveEndEvent;
import com.endcataclysm.event.EndEventType;
import com.endcataclysm.event.SupernovaTimeline;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * What this client currently shows. The server sends hard facts (which events run since when); this class turns them
 * into smooth intensities, so an event that is stopped, replaced or joined halfway never pops.
 */
public final class ClientEventState {
    private static final Map<EndEventType, Track> TRACKS = new EnumMap<>(EndEventType.class);
    private static ClientLevel currentLevel;
    private static int ticks;

    private ClientEventState() {
    }

    /** Drops everything when the player changes world or dimension. */
    public static void bindLevel(ClientLevel level) {
        if (currentLevel != level) {
            currentLevel = level;
            TRACKS.clear();
            LightningRenderer.clear();
            QuakeWaveRenderer.clear();
        }
    }

    public static void sync(ClientLevel level, List<ActiveEndEvent> events) {
        bindLevel(level);
        TRACKS.values().forEach(track -> track.stopped = true);
        for (ActiveEndEvent event : events) {
            Track track = TRACKS.computeIfAbsent(event.type(), type -> new Track());
            track.stopped = false;
            if (!event.equals(track.event)) {
                track.event = event;
                track.age = track.previousAge = Math.max(0, level.getGameTime() - event.startTime());
            }
        }
    }

    public static void tick(ClientLevel level) {
        ticks++;
        if (!TRACKS.isEmpty()) {
            TRACKS.values().removeIf(track -> track.tick(level.getGameTime()));
        }
    }

    /** True when nothing is running or fading: all other client code then returns immediately. */
    public static boolean isIdle() {
        return TRACKS.isEmpty();
    }

    /** Client ticks since start; stands still while the game is paused. */
    public static float time(float partialTick) {
        return ticks % 1_728_000 + partialTick;
    }

    public static int ticks() {
        return ticks;
    }

    /** Eased 0..1 strength of an event. */
    public static float intensity(EndEventType type, float partialTick) {
        Track track = TRACKS.get(type);
        if (track == null) {
            return 0.0F;
        }
        float value = Mth.lerp(partialTick, track.previousIntensity, track.intensity);
        return value * value * (3.0F - 2.0F * value);
    }

    /** The event behind a non-zero intensity, or {@code null}. */
    public static ActiveEndEvent event(EndEventType type) {
        Track track = TRACKS.get(type);
        return track == null ? null : track.event;
    }

    public static float age(EndEventType type, float partialTick) {
        Track track = TRACKS.get(type);
        return track == null ? 0.0F : Mth.lerp(partialTick, track.previousAge, track.age);
    }

    public static float progress(EndEventType type, float partialTick) {
        Track track = TRACKS.get(type);
        return track == null ? 0.0F
                : Mth.clamp(Mth.lerp(partialTick, track.previousAge, track.age) / track.event.duration(), 0.0F, 1.0F);
    }

    /** True in exactly one tick: when the event's age passes the given value. */
    public static boolean passed(EndEventType type, float atAge) {
        Track track = TRACKS.get(type);
        return track != null && !track.stopped && track.previousAge < atAge && track.age >= atAge;
    }

    /** Heading of the wind in radians, equal on all clients. */
    public static float windAngle(float partialTick) {
        ActiveEndEvent event = event(EndEventType.END_WIND);
        if (event == null) {
            event = event(EndEventType.END_STORM);
        }
        if (event == null) {
            return 0.0F;
        }
        float base = (event.seed() & 0xFFFF) / 65536.0F * Mth.TWO_PI;
        return base + 0.22F * Mth.sin(age(event.type(), partialTick) * 0.004F);
    }

    private static int baseFadeTicks(EndEventType type) {
        return switch (type) {
            case END_QUAKE, SUPERNOVA -> 50;
            case END_STORM -> 160;
            default -> 200;
        };
    }

    private static final class Track {
        private ActiveEndEvent event;
        private boolean stopped;
        private float age;
        private float previousAge;
        private float intensity;
        private float previousIntensity;

        /** @return true once the event has completely faded. */
        private boolean tick(long gameTime) {
            previousAge = age;
            previousIntensity = intensity;

            float drift = (gameTime - event.startTime()) - (age + 1.0F);
            // Small clock corrections from the server are absorbed gradually to keep animations fluid.
            age += Math.abs(drift) > 60.0F && !stopped ? drift + 1.0F : 1.0F + Mth.clamp(drift * 0.05F, -0.5F, 0.5F);

            float fadeTicks = Math.max(1.0F, Math.min(event.duration() / 3.0F,
                    (float) (baseFadeTicks(event.type()) / ClientConfig.TRANSITION_SPEED.get())));
            // The supernova's own timeline ends in a long fade, so only an early stop needs one here.
            float fadeOutAt = event.type() == EndEventType.SUPERNOVA ? event.duration() : event.duration() - fadeTicks;
            boolean fadingOut = stopped || age >= fadeOutAt;
            intensity = Mth.clamp(intensity + (fadingOut ? -1.0F : 1.0F) / fadeTicks, 0.0F, 1.0F);
            return fadingOut && intensity <= 0.0F && previousIntensity <= 0.0F;
        }
    }

    /** Volume factor for ordinary ambience; only a supernova lowers it. */
    public static float ambience() {
        float strength = intensity(EndEventType.SUPERNOVA, 1.0F);
        return strength <= 0.0F ? 1.0F
                : Mth.lerp(strength, 1.0F, SupernovaTimeline.ambience(progress(EndEventType.SUPERNOVA, 1.0F)));
    }
}
