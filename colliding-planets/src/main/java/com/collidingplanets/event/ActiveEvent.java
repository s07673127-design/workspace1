package com.collidingplanets.event;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

import java.util.Optional;

/**
 * An event that is in the sky now.
 *
 * @param seed decides every detail of the event, so that all players see the same meteors in the same places
 */
public record ActiveEvent(CosmicEvent event, long seed, int age, int duration) {
    public ActiveEvent older(int ticks) {
        return new ActiveEvent(event, seed, Math.min(age + ticks, duration), duration);
    }

    public boolean isOver() {
        return age >= duration;
    }

    /** Ends soon, but fades out instead of vanishing. */
    public ActiveEvent ending() {
        return new ActiveEvent(event, seed, age, Math.min(duration, age + fade()));
    }

    /** Ticks an event needs to appear and to vanish. */
    public int fade() {
        return event == CosmicEvent.METEOR_FIREBALL ? 20 : Math.min(200, duration / 4);
    }

    /** 0 to 1: how strongly the event can be seen. */
    public float strength(float partialTick) {
        float a = age + partialTick;
        float fade = Math.max(1, fade());
        float t = Math.max(0.0F, Math.min(1.0F, Math.min(a, duration - a) / fade));
        return t * t * (3.0F - 2.0F * t);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeEnum(event).writeLong(seed);
        buf.writeVarInt(age).writeVarInt(duration);
    }

    public static ActiveEvent read(FriendlyByteBuf buf) {
        return new ActiveEvent(buf.readEnum(CosmicEvent.class), buf.readLong(), buf.readVarInt(), buf.readVarInt());
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("event", event.id());
        tag.putLong("seed", seed);
        tag.putInt("age", age);
        tag.putInt("duration", duration);
        return tag;
    }

    public static Optional<ActiveEvent> load(CompoundTag tag) {
        return CosmicEvent.byId(tag.getString("event"))
                .map(e -> new ActiveEvent(e, tag.getLong("seed"), tag.getInt("age"), tag.getInt("duration")));
    }
}
