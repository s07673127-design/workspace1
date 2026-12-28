package com.civilizations.network;

import com.civilizations.citizen.Memory;
import com.civilizations.quest.QuestView;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

/** What a player may know about the own standing. */
public record Profile(List<Standing> standings, List<QuestView> quests) {
    public static final Profile EMPTY = new Profile(List.of(), List.of());

    public record Standing(ResourceLocation civilization, float reputation, Map<Memory, Integer> memories) {
    }

    void write(FriendlyByteBuf buf) {
        buf.writeCollection(standings, (out, standing) -> {
            out.writeResourceLocation(standing.civilization);
            out.writeFloat(standing.reputation);
            out.writeMap(standing.memories, FriendlyByteBuf::writeEnum, FriendlyByteBuf::writeVarInt);
        });
        buf.writeCollection(quests, (out, quest) -> quest.write(out));
    }

    static Profile read(FriendlyByteBuf buf) {
        return new Profile(buf.readList(in -> new Standing(in.readResourceLocation(), in.readFloat(),
                in.readMap(key -> key.readEnum(Memory.class), FriendlyByteBuf::readVarInt))), buf.readList(QuestView::read));
    }
}
