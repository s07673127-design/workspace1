package com.enderguardian.network;

import com.enderguardian.data.WorldMode;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

import java.util.List;

/** What the journal shows. */
public record Profile(WorldMode mode, boolean met, Component name, int trust, int memories, int completed, List<Entry> quests) {
    public static final Profile EMPTY = new Profile(WorldMode.UNDECIDED, false, Component.empty(), 0, 0, 0, List.of());

    public record Entry(Component title, Component goal, int value, int count) {
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeEnum(mode);
        buf.writeBoolean(met);
        buf.writeComponent(name);
        buf.writeVarInt(trust);
        buf.writeVarInt(memories);
        buf.writeVarInt(completed);
        buf.writeCollection(quests, (out, quest) -> {
            out.writeComponent(quest.title);
            out.writeComponent(quest.goal);
            out.writeVarInt(quest.value);
            out.writeVarInt(quest.count);
        });
    }

    public static Profile read(FriendlyByteBuf buf) {
        return new Profile(buf.readEnum(WorldMode.class), buf.readBoolean(), buf.readComponent(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readList(in -> new Entry(in.readComponent(), in.readComponent(), in.readVarInt(), in.readVarInt())));
    }
}
