package com.enderguardian.minigame;

import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.function.Supplier;

/** Games on a board against her. */
public enum GameKind {
    TIC_TAC_TOE(3, 3, LineBoard::ticTacToe), FOUR(7, 6, LineBoard::fourInARow), CHESS(8, 8, ChessBoard::start);

    public final int width;
    public final int height;
    private final Supplier<Board> start;

    GameKind(int width, int height, Supplier<Board> start) {
        this.width = width;
        this.height = height;
        this.start = start;
    }

    public Board start() {
        return start.get();
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Component title() {
        return Component.translatable("gui.enderguardian.game." + id());
    }
}
