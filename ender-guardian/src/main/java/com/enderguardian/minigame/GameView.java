package com.enderguardian.minigame;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * What the window of a board game shows.
 *
 * @param entity  the dragon, -1 closes the window
 * @param side    side of the player; the board is turned so that it is at the bottom
 * @param moves   what the player may do now
 * @param last    the last move, or -1
 * @param line    id of the last sentence
 */
public record GameView(int entity, Component speaker, GameKind kind, int side, byte[] cells, List<Integer> moves, int last, Status status, String line,
                       int wins, int losses) {
    public enum Status { YOUR_TURN, CHECK, THINKING, WON, LOST, DRAW;

        public boolean isOver() {
            return ordinal() >= WON.ordinal();
        }
    }

    public static GameView closed() {
        return new GameView(-1, Component.empty(), GameKind.CHESS, 0, new byte[0], List.of(), -1, Status.DRAW, "", 0, 0);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeInt(entity);
        buf.writeComponent(speaker);
        buf.writeEnum(kind);
        buf.writeVarInt(side);
        buf.writeByteArray(cells);
        buf.writeCollection(moves, FriendlyByteBuf::writeVarInt);
        buf.writeInt(last);
        buf.writeEnum(status);
        buf.writeUtf(line);
        buf.writeVarInt(wins);
        buf.writeVarInt(losses);
    }

    public static GameView read(FriendlyByteBuf buf) {
        return new GameView(buf.readInt(), buf.readComponent(), buf.readEnum(GameKind.class), buf.readVarInt(), buf.readByteArray(64),
                buf.readList(FriendlyByteBuf::readVarInt), buf.readInt(), buf.readEnum(Status.class), buf.readUtf(), buf.readVarInt(), buf.readVarInt());
    }
}
