package com.civilizations.dialogue;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Everything a client needs to show a conversation. */
public record DialogueView(int entity, ResourceLocation civilization, Kind kind, Component name, Component title,
                           int reputation, List<Component> lines, List<Option> options) {
    public enum Kind {
        TALK, DUEL_OFFER, DUEL_DECISION
    }

    /** @param hint shown as a tooltip, for example why the option is not available */
    public record Option(String action, Component label, boolean enabled, Component hint) {
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entity);
        buf.writeResourceLocation(civilization);
        buf.writeEnum(kind);
        buf.writeComponent(name);
        buf.writeComponent(title);
        buf.writeVarInt(reputation);
        buf.writeCollection(lines, FriendlyByteBuf::writeComponent);
        buf.writeCollection(options, (out, option) -> {
            out.writeUtf(option.action);
            out.writeComponent(option.label);
            out.writeBoolean(option.enabled);
            out.writeComponent(option.hint);
        });
    }

    public static DialogueView read(FriendlyByteBuf buf) {
        return new DialogueView(buf.readVarInt(), buf.readResourceLocation(), buf.readEnum(Kind.class), buf.readComponent(),
                buf.readComponent(), buf.readVarInt(), buf.readList(FriendlyByteBuf::readComponent),
                buf.readList(in -> new Option(in.readUtf(), in.readComponent(), in.readBoolean(), in.readComponent())));
    }
}
