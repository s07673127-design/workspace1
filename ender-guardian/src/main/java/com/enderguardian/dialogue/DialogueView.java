package com.enderguardian.dialogue;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * What the conversation window shows.
 *
 * @param line    id of the sentence, empty if nothing was said yet
 * @param details facts below the sentence, for quests
 * @param options an empty list closes the window
 */
public record DialogueView(int entity, Component speaker, String line, List<Component> details, List<Option> options, int trust) {
    public enum Style { NORMAL, QUEST, HOSTILE, QUIET }

    public record Option(Component label, Style style) {
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entity);
        buf.writeComponent(speaker);
        buf.writeUtf(line);
        buf.writeCollection(details, FriendlyByteBuf::writeComponent);
        buf.writeCollection(options, (out, option) -> {
            out.writeComponent(option.label);
            out.writeEnum(option.style);
        });
        buf.writeVarInt(trust);
    }

    public static DialogueView read(FriendlyByteBuf buf) {
        return new DialogueView(buf.readVarInt(), buf.readComponent(), buf.readUtf(), buf.readList(FriendlyByteBuf::readComponent),
                buf.readList(in -> new Option(in.readComponent(), in.readEnum(Style.class))), buf.readVarInt());
    }
}
