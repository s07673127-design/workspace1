package com.enderguardian;

import com.enderguardian.minigame.Board;
import com.enderguardian.minigame.ChessBoard;
import com.enderguardian.minigame.LineBoard;
import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rules of the board games. The numbers of chess positions are the well-known ones for checking move generators. */
class BoardGamesTest {
    private static long count(ChessBoard board, int depth) {
        if (depth == 1) {
            return board.moves().size();
        }
        long sum = 0;
        for (int move : board.moves()) {
            ChessBoard next = board.copy();
            next.play(move);
            sum += count(next, depth - 1);
        }
        return sum;
    }

    private static int move(String text) {
        return cell(text.substring(0, 2)) | cell(text.substring(2, 4)) << 6;
    }

    private static int cell(String name) {
        return name.charAt(0) - 'a' + (8 - (name.charAt(1) - '0')) * 8;
    }

    private static ChessBoard after(ChessBoard board, String... moves) {
        for (String move : moves) {
            board.play(move(move));
        }
        return board;
    }

    @Test
    void chessKnowsExactlyTheAllowedMoves() {
        assertEquals(8902, count(ChessBoard.start(), 3));
        assertEquals(97862, count(ChessBoard.fromFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"), 3));
        assertEquals(43238, count(ChessBoard.fromFen("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1"), 4));
        assertEquals(9467, count(ChessBoard.fromFen("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1"), 3));
        assertEquals(62379, count(ChessBoard.fromFen("rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8"), 3));
    }

    @Test
    void chessEndsWhenItShould() {
        ChessBoard mate = after(ChessBoard.start(), "f2f3", "e7e5", "g2g4", "d8h4");
        assertTrue(mate.isOver() && mate.isCheck());
        assertEquals(1, mate.winner());
        ChessBoard stalemate = ChessBoard.fromFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1");
        assertTrue(stalemate.isOver());
        assertEquals(Board.NOBODY, stalemate.winner());
        ChessBoard repeated = after(ChessBoard.start(), "g1f3", "g8f6", "f3g1", "f6g8", "g1f3", "g8f6", "f3g1");
        assertFalse(repeated.isOver());
        assertTrue(after(repeated, "f6g8").isOver());
        assertTrue(ChessBoard.fromFen("8/8/4k3/8/8/3NK3/8/8 w - - 0 1").isOver());
        assertTrue(ChessBoard.fromFen("8/8/4k3/8/8/3RK3/8/8 w - - 100 90").isOver());
        assertThrows(IllegalArgumentException.class, () -> after(ChessBoard.start(), "e2e5"));
    }

    @Test
    void sheFindsMateAndTakesWhatIsOffered() {
        ChessBoard mate = ChessBoard.fromFen("6k1/5ppp/8/8/8/8/8/K2R4 w - - 0 1");
        ChessBoard queen = ChessBoard.fromFen("rnb1kbnr/pppp1ppp/8/4p1q1/3P4/8/PPP1PPPP/RNBQKBNR w KQkq - 0 1");
        for (int seed = 0; seed < 10; seed++) {
            assertEquals(move("d1d8"), mate.think(new Random(seed)));
            assertEquals(move("c1g5"), queen.think(new Random(seed)));
        }
    }

    @Test
    void sheNeedsLittleTimeForAMove() {
        ChessBoard board = ChessBoard.fromFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1");
        board.think(new Random(1));
        long before = System.nanoTime();
        board.think(new Random(2));
        long millis = (System.nanoTime() - before) / 1000000;
        System.out.println("Chess move: " + millis + " ms");
        assertTrue(millis < 3000, millis + " ms");
    }

    @Test
    void linesWin() {
        Board three = LineBoard.ticTacToe();
        for (int move : new int[]{0, 1, 4, 2, 8}) {
            three.play(move);
        }
        assertEquals(0, three.winner());
        assertTrue(three.isOver() && three.moves().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> three.play(3));
        Board four = LineBoard.fourInARow();
        // A staircase: columns 0 to 3 filled so that side 0 gets the diagonal.
        for (int move : new int[]{0, 1, 1, 2, 2, 3, 2, 3, 3, 6, 3}) {
            four.play(move);
        }
        assertEquals(0, four.winner());
    }

    @Test
    void sheSeesFourInTimeAndCompletesHerOwn() {
        Board danger = LineBoard.fourInARow();
        for (int move : new int[]{0, 6, 0, 6, 0}) {
            danger.play(move);
        }
        Board chance = LineBoard.fourInARow();
        for (int move : new int[]{0, 6, 0, 6, 1, 6, 3}) {
            chance.play(move);
        }
        for (int seed = 0; seed < 10; seed++) {
            assertEquals(0, danger.think(new Random(seed)));
            assertEquals(6, chance.think(new Random(seed)));
        }
    }

    /** Both sides play by themselves: every move is allowed and every game ends; three in a row can be won by careless opponents of both sides. */
    @Test
    void wholeGamesEnd() {
        int[] results = new int[3];
        for (int seed = 0; seed < 60; seed++) {
            results[1 + finish(LineBoard::ticTacToe, seed)]++;
        }
        assertTrue(results[1] + results[2] > 5, "Nobody ever wins three in a row");
        for (int seed = 0; seed < 4; seed++) {
            finish(LineBoard::fourInARow, seed);
        }
        finish(() -> ChessBoard.fromFen("8/5k2/8/8/8/8/1R3K2/R7 w - - 0 1"), 5);
    }

    private static int finish(Supplier<Board> start, int seed) {
        Board board = start.get();
        Random random = new Random(seed);
        int moves = 0;
        while (!board.isOver()) {
            int move = board.think(random);
            assertTrue(board.moves().contains(move));
            board.play(move);
            assertTrue(++moves < 600);
        }
        return board.winner();
    }
}
