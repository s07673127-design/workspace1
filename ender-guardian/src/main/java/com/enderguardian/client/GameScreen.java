package com.enderguardian.client;

import com.enderguardian.EnderGuardian;
import com.enderguardian.minigame.ChessBoard;
import com.enderguardian.minigame.GameKind;
import com.enderguardian.minigame.GameView;
import com.enderguardian.minigame.MiniGames;
import com.enderguardian.network.GuardianNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;

import java.util.List;

/** A board on the right side of the window; she sits behind it on the left. */
final class GameScreen extends Screen {
    private static final ResourceLocation PIECES = EnderGuardian.id("textures/gui/pieces.png");
    private static final int TEXT_WIDTH = 116;
    private static final int LIGHT = 0xFFD9CDE8;
    private static final int DARK = 0xFF6B4A8C;
    private static final int HOLE = 0xFF0C0716;

    private GameView view;
    private int cell;
    private int left;
    private int top;
    private int boardX;
    private int boardY;
    private int panelHeight;
    /** Chosen chess piece, or -1. */
    private int chosen = -1;
    /** Target of a pawn that becomes another piece, or -1. */
    private int promoting = -1;
    private boolean closed;

    GameScreen(GameView view) {
        super(view.kind().title());
        this.view = view;
    }

    void update(GameView next) {
        if (next.entity() < 0) {
            closed = true;
            super.onClose();
            return;
        }
        if (next.last() >= 0 && next.last() != view.last()) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.STONE_PLACE, 1.3F));
        }
        view = next;
        chosen = promoting = -1;
        rebuildWidgets();
    }

    @Override
    protected void init() {
        GameKind kind = view.kind();
        cell = Math.max(12, Math.min(kind == GameKind.TIC_TAC_TOE ? 44 : 24, Math.min((height - 28) / kind.height, (width - TEXT_WIDTH - 50) / kind.width)));
        int boardHeight = cell * kind.height;
        panelHeight = Math.max(boardHeight + 20, 150);
        int panelWidth = TEXT_WIDTH + cell * kind.width + 32;
        left = width - panelWidth - 6;
        top = (height - panelHeight) / 2;
        boardX = left + TEXT_WIDTH + 22;
        boardY = top + (panelHeight - boardHeight) / 2;
        int y = top + panelHeight - 26;
        addRenderableWidget(new GuardianGui.Button(left + 10, y, TEXT_WIDTH, 16, Component.translatable("gui.enderguardian.game.leave"), GuardianGui.MUTED, this::onClose));
        if (view.status().isOver()) {
            addRenderableWidget(new GuardianGui.Button(left + 10, y - 19, TEXT_WIDTH, 16, Component.translatable("gui.enderguardian.game.again"), GuardianGui.GOLD,
                    () -> GuardianNetwork.move(MiniGames.AGAIN)));
        }
    }

    @Override
    public void tick() {
        if (minecraft == null || minecraft.level == null || minecraft.level.getEntity(view.entity()) == null || minecraft.player == null || !minecraft.player.isAlive()) {
            onClose();
        }
    }

    // ---- fields ----------------------------------------------------------------------------------------------------

    /** The side of the player is always at the bottom, which only matters for chess. */
    private int turned(int field) {
        return view.kind() == GameKind.CHESS && view.side() == 1 ? 63 - field : field;
    }

    private int fieldAt(double mouseX, double mouseY) {
        int x = (int) Math.floor((mouseX - boardX) / cell);
        int y = (int) Math.floor((mouseY - boardY) / cell);
        return x < 0 || y < 0 || x >= view.kind().width || y >= view.kind().height ? -1 : turned(y * view.kind().width + x);
    }

    private int fieldX(int field) {
        return boardX + turned(field) % view.kind().width * cell;
    }

    private int fieldY(int field) {
        return boardY + turned(field) / view.kind().width * cell;
    }

    /** Field where a stone thrown into this column lands. */
    private int landing(int column) {
        int field = column;
        while (field + 7 < view.cells().length && view.cells()[field + 7] == 0) {
            field += 7;
        }
        return field;
    }

    private int lastField() {
        int last = view.last();
        if (last < 0 || view.kind() == GameKind.TIC_TAC_TOE) {
            return last;
        }
        if (view.kind() == GameKind.CHESS) {
            return ChessBoard.to(last);
        }
        int field = last;
        while (view.cells()[field] == 0) {
            field += 7;
        }
        return field;
    }

    // ---- drawing ---------------------------------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        GuardianGui.panel(graphics, left, top, width - 6 - left, panelHeight);
        int x = left + 10;
        int y = GuardianGui.wrapped(graphics, font, view.kind().title(), x, top + 11, TEXT_WIDTH, GuardianGui.GOLD) + 3;
        Component mood = GuardianGui.mood(minecraft.level == null ? null : minecraft.level.getEntity(view.entity()));
        graphics.drawString(font, view.speaker(), x, y, GuardianGui.TEXT, false);
        graphics.drawString(font, mood, x + font.width(view.speaker()) + 6, y, GuardianGui.VIOLET, false);
        y = GuardianGui.wrapped(graphics, font, Component.translatable("gui.enderguardian.game.score", view.wins(), view.losses()), x, y + 11, TEXT_WIDTH, GuardianGui.MUTED);
        int color = switch (view.status()) {
            case WON -> GuardianGui.GREEN;
            case LOST, CHECK -> GuardianGui.RED;
            case THINKING -> GuardianGui.MUTED;
            default -> GuardianGui.GOLD;
        };
        y = GuardianGui.wrapped(graphics, font, Component.translatable("gui.enderguardian.game.status." + view.status().name().toLowerCase(java.util.Locale.ROOT)), x, y + 4, TEXT_WIDTH, color);
        if (!view.line().isEmpty()) {
            GuardianGui.wrapped(graphics, font, VoicePlayer.text(view.line()), x, y + 6, TEXT_WIDTH, GuardianGui.TEXT);
        }
        int hovered = promoting >= 0 ? -1 : fieldAt(mouseX, mouseY);
        GuardianGui.frame(graphics, boardX - 2, boardY - 2, cell * view.kind().width + 4, cell * view.kind().height + 4, GuardianGui.GOLD);
        switch (view.kind()) {
            case CHESS -> chess(graphics, hovered);
            case FOUR -> four(graphics, hovered);
            default -> three(graphics, hovered);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        if (promoting >= 0) {
            promotion(graphics, mouseX, mouseY);
        }
    }

    private void chess(GuiGraphics graphics, int hovered) {
        for (int field = 0; field < 64; field++) {
            int x = fieldX(field);
            int y = fieldY(field);
            graphics.fill(x, y, x + cell, y + cell, (field % 8 + field / 8) % 2 == 0 ? LIGHT : DARK);
            if (view.last() >= 0 && (field == ChessBoard.from(view.last()) || field == ChessBoard.to(view.last()))) {
                graphics.fill(x, y, x + cell, y + cell, 0x70E2B85A);
            }
            if (view.status() == GameView.Status.CHECK && view.cells()[field] == ChessBoard.KING + view.side() * ChessBoard.BLACK) {
                graphics.fill(x, y, x + cell, y + cell, 0x90FF3030);
            }
            if (field == chosen || field == hovered && canStart(field)) {
                graphics.fill(x, y, x + cell, y + cell, 0x80B566F0);
            }
            piece(graphics, view.cells()[field], x, y, cell);
            if (chosen >= 0 && canMove(chosen, field)) {
                int edge = field == hovered ? cell / 5 : cell * 2 / 5;
                graphics.fill(x + edge, y + edge, x + cell - edge, y + cell - edge, 0xB05BD07A);
            }
        }
    }

    private static void piece(GuiGraphics graphics, int piece, int x, int y, int size) {
        if (piece > 0) {
            graphics.blit(PIECES, x, y, size, size, (piece - 1) % 6 * 16, (piece - 1) / 6 * 16, 16, 16, 96, 48);
        }
    }

    private void four(GuiGraphics graphics, int hovered) {
        int column = hovered < 0 ? -1 : hovered % 7;
        int target = column >= 0 && view.moves().contains(column) ? landing(column) : -1;
        int last = lastField();
        for (int field = 0; field < view.cells().length; field++) {
            int x = fieldX(field);
            int y = fieldY(field);
            graphics.fill(x, y, x + cell, y + cell, field % 7 == column && target >= 0 ? 0xFF5A3A80 : 0xFF3C2358);
            stone(graphics, view.cells()[field], x, y, field == last, field == target);
        }
    }

    private void three(GuiGraphics graphics, int hovered) {
        int last = lastField();
        for (int field = 0; field < 9; field++) {
            int x = fieldX(field);
            int y = fieldY(field);
            graphics.fill(x, y, x + cell, y + cell, 0xFF3C2358);
            graphics.fill(x + 1, y + 1, x + cell - 1, y + cell - 1, field == hovered && view.moves().contains(field) ? 0xFF5A3A80 : 0xFF1C1030);
            int owner = view.cells()[field];
            if (owner > 0) {
                boolean mine = owner == view.side() + 1;
                graphics.blit(PIECES, x + 4, y + 4, cell - 8, cell - 8, mine ? 0 : 16, 32, 16, 16, 96, 48);
                if (field == last) {
                    GuardianGui.frame(graphics, x + 2, y + 2, cell - 4, cell - 4, GuardianGui.GOLD);
                }
            }
        }
    }

    /** Golden stones belong to the player, violet ones to her. */
    private void stone(GuiGraphics graphics, int owner, int x, int y, boolean last, boolean target) {
        int u = owner == 0 ? target ? 80 : 64 : owner == view.side() + 1 ? 32 : 48;
        graphics.blit(PIECES, x + 1, y + 1, cell - 2, cell - 2, u, 32, 16, 16, 96, 48);
        if (last) {
            GuardianGui.frame(graphics, x, y, cell, cell, GuardianGui.GOLD);
        }
    }

    private int promotionX() {
        return boardX + cell * 2;
    }

    private int promotionY() {
        return boardY + cell * 7 / 2;
    }

    private void promotion(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = promotionX();
        int y = promotionY();
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 200.0F);
        graphics.fill(boardX, boardY, boardX + cell * 8, boardY + cell * 8, 0xA0080410);
        GuardianGui.panel(graphics, x - 6, y - 6, cell * 4 + 12, cell + 12);
        for (int i = 0; i < 4; i++) {
            boolean lit = mouseX >= x + i * cell && mouseX < x + (i + 1) * cell && mouseY >= y && mouseY < y + cell;
            graphics.fill(x + i * cell, y, x + (i + 1) * cell, y + cell, lit ? GuardianGui.VIOLET : HOLE | 0x303030);
            piece(graphics, ChessBoard.QUEEN - i + view.side() * ChessBoard.BLACK, x + i * cell, y, cell);
        }
        graphics.pose().popPose();
    }

    // ---- input -----------------------------------------------------------------------------------------------------

    private boolean canStart(int field) {
        return view.moves().stream().anyMatch(move -> ChessBoard.from(move) == field);
    }

    private List<Integer> movesBetween(int from, int to) {
        return view.moves().stream().filter(move -> ChessBoard.from(move) == from && ChessBoard.to(move) == to).toList();
    }

    private boolean canMove(int from, int to) {
        return !movesBetween(from, to).isEmpty();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (promoting >= 0) {
            int choice = (int) Math.floor((mouseX - promotionX()) / cell);
            if (choice >= 0 && choice < 4 && mouseY >= promotionY() && mouseY < promotionY() + cell) {
                GuardianNetwork.move(chosen | promoting << 6 | ChessBoard.QUEEN - choice << 12);
            }
            promoting = chosen = -1;
            return true;
        }
        int field = fieldAt(mouseX, mouseY);
        if (field < 0 || button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (view.kind() != GameKind.CHESS) {
            int move = view.kind() == GameKind.FOUR ? field % 7 : field;
            if (view.moves().contains(move)) {
                GuardianNetwork.move(move);
            }
            return true;
        }
        List<Integer> moves = chosen < 0 ? List.of() : movesBetween(chosen, field);
        if (moves.size() > 1) {
            promoting = field;
        } else if (moves.size() == 1) {
            GuardianNetwork.move(moves.get(0));
            chosen = -1;
        } else {
            chosen = field != chosen && canStart(field) ? field : -1;
        }
        return true;
    }

    @Override
    public void onClose() {
        if (!closed) {
            closed = true;
            GuardianNetwork.move(MiniGames.LEAVE);
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
