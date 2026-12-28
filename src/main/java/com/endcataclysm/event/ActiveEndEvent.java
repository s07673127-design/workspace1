package com.endcataclysm.event;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

/**
 * One running event. Game time is shared by all dimensions and synchronised by vanilla, so transmitting the start time
 * once is enough for every client to stay in step.
 *
 * @param seed     drives everything random-looking (wind heading, star position, ...) identically on all clients
 * @param severity ordinal of {@link QuakeSeverity}; 0 for other events
 */
public record ActiveEndEvent(EndEventType type, long startTime, int duration, long seed, int severity) {

    public long endTime() {
        return startTime + duration;
    }

    public boolean isExpired(long gameTime) {
        // A start in the future means the world clock was rolled back; such an event could otherwise never end.
        return gameTime >= endTime() || gameTime < startTime;
    }

    public QuakeSeverity quakeSeverity() {
        return QuakeSeverity.byOrdinal(severity);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeEnum(type);
        buf.writeLong(startTime);
        buf.writeVarInt(duration);
        buf.writeLong(seed);
        buf.writeVarInt(severity);
    }

    public static ActiveEndEvent read(FriendlyByteBuf buf) {
        return new ActiveEndEvent(buf.readEnum(EndEventType.class), buf.readLong(), Math.max(1, buf.readVarInt()),
                buf.readLong(), buf.readVarInt());
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Type", type.id());
        tag.putLong("Start", startTime);
        tag.putInt("Duration", duration);
        tag.putLong("Seed", seed);
        tag.putInt("Severity", severity);
        return tag;
    }

    /** @return the stored event, or {@code null} if the data is not usable. */
    public static ActiveEndEvent load(CompoundTag tag) {
        EndEventType type = EndEventType.byId(tag.getString("Type"));
        int duration = tag.getInt("Duration");
        if (type == null || duration <= 0) {
            return null;
        }
        return new ActiveEndEvent(type, tag.getLong("Start"), duration, tag.getLong("Seed"), tag.getInt("Severity"));
    }
}
