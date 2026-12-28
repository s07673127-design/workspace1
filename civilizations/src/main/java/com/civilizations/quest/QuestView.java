package com.civilizations.quest;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** A quest as shown to one player. */
public record QuestView(ResourceLocation id, ResourceLocation civilization, State state, Component title,
                        Component description, List<Goal> goals, List<ItemStack> rewards, int experience,
                        float reputation, int requiredReputation, boolean repeatable) {
    public enum State {
        READY, ACTIVE, AVAILABLE, LOCKED, WAITING
    }

    public record Goal(Component description, int progress, int count) {
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeResourceLocation(id);
        buf.writeResourceLocation(civilization);
        buf.writeEnum(state);
        buf.writeComponent(title);
        buf.writeComponent(description);
        buf.writeCollection(goals, (out, goal) -> {
            out.writeComponent(goal.description);
            out.writeVarInt(goal.progress);
            out.writeVarInt(goal.count);
        });
        buf.writeCollection(rewards, FriendlyByteBuf::writeItem);
        buf.writeVarInt(experience);
        buf.writeFloat(reputation);
        buf.writeVarInt(requiredReputation);
        buf.writeBoolean(repeatable);
    }

    public static QuestView read(FriendlyByteBuf buf) {
        return new QuestView(buf.readResourceLocation(), buf.readResourceLocation(), buf.readEnum(State.class),
                buf.readComponent(), buf.readComponent(),
                buf.readList(in -> new Goal(in.readComponent(), in.readVarInt(), in.readVarInt())),
                buf.readList(FriendlyByteBuf::readItem), buf.readVarInt(), buf.readFloat(), buf.readVarInt(),
                buf.readBoolean());
    }
}
