package com.enderguardian.minigame;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/** Tic-tac-toe and four in a row: whoever has enough stones in a line wins. A move is a field, or a column if stones fall down. */
public final class LineBoard implements Board {
    private static final int[][] DIRECTIONS = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};
    private static final int WIN = 100000;

    private final int width;
    private final int height;
    private final int length;
    private final boolean falling;
    private final byte[] cells;
    private int side;
    private int stones;
    private int winner = NOBODY;

    private LineBoard(int width, int height, int length, boolean falling, byte[] cells) {
        this.width = width;
        this.height = height;
        this.length = length;
        this.falling = falling;
        this.cells = cells;
    }

    public static LineBoard ticTacToe() {
        return new LineBoard(3, 3, 3, false, new byte[9]);
    }

    public static LineBoard fourInARow() {
        return new LineBoard(7, 6, 4, true, new byte[42]);
    }

    @Override
    public int side() {
        return side;
    }

    @Override
    public List<Integer> moves() {
        List<Integer> moves = new ArrayList<>();
        if (!isOver()) {
            int count = falling ? width : cells.length;
            for (int i = 0; i < count; i++) {
                // From the middle outwards: the best moves first makes the search much faster.
                int move = falling ? (width / 2 + (i % 2 == 0 ? -1 : 1) * ((i + 1) / 2)) : i;
                if (cells[move] == 0) {
                    moves.add(move);
                }
            }
        }
        return moves;
    }

    private int landing(int move) {
        int cell = move;
        while (falling && cell + width < cells.length && cells[cell + width] == 0) {
            cell += width;
        }
        return cell;
    }

    @Override
    public void play(int move) {
        if (isOver() || move < 0 || move >= (falling ? width : cells.length) || cells[move] != 0) {
            throw new IllegalArgumentException("Move " + move + " is not allowed");
        }
        int cell = landing(move);
        cells[cell] = (byte) (side + 1);
        stones++;
        if (completes(cell)) {
            winner = side;
        }
        side = 1 - side;
    }

    private boolean completes(int cell) {
        for (int[] direction : DIRECTIONS) {
            if (1 + run(cell, direction[0], direction[1]) + run(cell, -direction[0], -direction[1]) >= length) {
                return true;
            }
        }
        return false;
    }

    private int run(int cell, int dx, int dy) {
        int count = 0;
        int x = cell % width + dx;
        int y = cell / width + dy;
        while (x >= 0 && x < width && y >= 0 && y < height && cells[y * width + x] == cells[cell]) {
            count++;
            x += dx;
            y += dy;
        }
        return count;
    }

    @Override
    public boolean isOver() {
        return winner != NOBODY || stones == cells.length;
    }

    @Override
    public int winner() {
        return winner;
    }

    @Override
    public byte[] cells() {
        return cells.clone();
    }

    @Override
    public int think(RandomGenerator random) {
        List<Integer> moves = moves();
        // Three in a row is always a draw for somebody who never errs, and nobody likes to play against that.
        if (!falling && random.nextInt(4) == 0) {
            return moves.get(random.nextInt(moves.size()));
        }
        int best = moves.get(0);
        int bestScore = Integer.MIN_VALUE;
        for (int move : moves) {
            LineBoard next = copy();
            next.play(move);
            int score = -next.search(falling ? 5 : 8, -WIN * 2, WIN * 2) * 8 + random.nextInt(8);
            if (score > bestScore) {
                best = move;
                bestScore = score;
            }
        }
        return best;
    }

    /** Value for the side whose turn it is. */
    private int search(int depth, int alpha, int beta) {
        if (winner != NOBODY) {
            return -WIN - depth;
        }
        if (isOver()) {
            return 0;
        }
        if (depth == 0) {
            return estimate();
        }
        for (int move : moves()) {
            LineBoard next = copy();
            next.play(move);
            alpha = Math.max(alpha, -next.search(depth - 1, -beta, -alpha));
            if (alpha >= beta) {
                break;
            }
        }
        return alpha;
    }

    /** Every line that can still be completed counts, the fuller the more. */
    private int estimate() {
        int score = 0;
        for (int cell = 0; cell < cells.length; cell++) {
            for (int[] direction : DIRECTIONS) {
                int endX = cell % width + direction[0] * (length - 1);
                int endY = cell / width + direction[1] * (length - 1);
                if (endX >= width || endY < 0 || endY >= height) {
                    continue;
                }
                int mine = 0;
                int theirs = 0;
                for (int i = 0; i < length; i++) {
                    int stone = cells[cell + i * (direction[0] + direction[1] * width)];
                    mine += stone == side + 1 ? 1 : 0;
                    theirs += stone == 2 - side ? 1 : 0;
                }
                if (theirs == 0) {
                    score += mine * mine;
                } else if (mine == 0) {
                    score -= theirs * theirs;
                }
            }
        }
        return score;
    }

    @Override
    public LineBoard copy() {
        LineBoard copy = new LineBoard(width, height, length, falling, cells.clone());
        copy.side = side;
        copy.stones = stones;
        copy.winner = winner;
        return copy;
    }
}
