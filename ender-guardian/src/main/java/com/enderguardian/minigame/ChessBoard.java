package com.enderguardian.minigame;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Chess with all rules: castling, en passant, promotion, stalemate, repetition, fifty moves and too few pieces.
 * Field 0 is a8, field 63 is h1. A move is {@code from | to << 6 | promotion << 12}.
 */
public final class ChessBoard implements Board {
    public static final int PAWN = 1;
    public static final int KNIGHT = 2;
    public static final int BISHOP = 3;
    public static final int ROOK = 4;
    public static final int QUEEN = 5;
    public static final int KING = 6;
    /** Added to the pieces of side 1. */
    public static final int BLACK = 6;

    private static final int[][] STRAIGHT = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[][] DIAGONAL = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    private static final int[][] ALL = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    private static final int[][] JUMPS = {{1, 2}, {2, 1}, {-1, 2}, {-2, 1}, {1, -2}, {2, -1}, {-1, -2}, {-2, -1}};
    private static final int[] VALUE = {0, 100, 320, 330, 500, 900, 0};
    private static final int MATE = 100000;
    private static final int DEPTH = 3;
    /** More positions than this are never looked at for one move. */
    private static final int LIMIT = 400000;

    private final byte[] cells;
    private int side;
    /** Bits: white king side, white queen side, black king side, black queen side. */
    private int castling;
    /** Field a pawn has just jumped over, or -1. */
    private int passed;
    private int quiet;
    private boolean took;
    private final List<String> history;
    private List<Integer> legal;

    private ChessBoard(byte[] cells, List<String> history) {
        this.cells = cells;
        this.history = history;
    }

    public static ChessBoard start() {
        return fromFen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1");
    }

    public static ChessBoard fromFen(String fen) {
        String[] parts = fen.split(" ");
        ChessBoard board = new ChessBoard(new byte[64], new ArrayList<>());
        int cell = 0;
        for (char letter : parts[0].toCharArray()) {
            if (Character.isDigit(letter)) {
                cell += letter - '0';
            } else if (letter != '/') {
                board.cells[cell++] = (byte) (" PNBRQKpnbrqk".indexOf(letter));
            }
        }
        board.side = parts[1].equals("w") ? 0 : 1;
        for (int i = 0; i < 4; i++) {
            board.castling |= parts[2].indexOf("KQkq".charAt(i)) >= 0 ? 1 << i : 0;
        }
        board.passed = parts[3].equals("-") ? -1 : parts[3].charAt(0) - 'a' + (8 - (parts[3].charAt(1) - '0')) * 8;
        board.quiet = Integer.parseInt(parts[4]);
        board.history.add(board.key());
        return board;
    }

    public static int from(int move) {
        return move & 63;
    }

    public static int to(int move) {
        return move >> 6 & 63;
    }

    public static int promotion(int move) {
        return move >> 12;
    }

    private static int move(int from, int to, int promotion) {
        return from | to << 6 | promotion << 12;
    }

    private static int kind(int piece) {
        return piece > BLACK ? piece - BLACK : piece;
    }

    private static int owner(int piece) {
        return piece == 0 ? NOBODY : piece > BLACK ? 1 : 0;
    }

    @Override
    public int side() {
        return side;
    }

    private String key() {
        return new String(cells, java.nio.charset.StandardCharsets.ISO_8859_1) + side + castling + ',' + passed;
    }

    // ---- moves -----------------------------------------------------------------------------------------------------

    @Override
    public List<Integer> moves() {
        if (legal == null) {
            legal = isDraw() ? List.of() : List.copyOf(legalMoves());
        }
        return legal;
    }

    private List<Integer> legalMoves() {
        List<Integer> moves = candidates(false);
        moves.removeIf(move -> {
            ChessBoard next = child();
            next.apply(move);
            return next.isAttacked(next.king(side), 1 - side);
        });
        return moves;
    }

    /** Moves by the way the pieces go, without looking whether the own king is safe afterwards. */
    private List<Integer> candidates(boolean onlyTaking) {
        List<Integer> moves = new ArrayList<>(48);
        for (int from = 0; from < 64; from++) {
            if (owner(cells[from]) != side) {
                continue;
            }
            switch (kind(cells[from])) {
                case PAWN -> pawn(moves, from, onlyTaking);
                case KNIGHT -> walk(moves, from, JUMPS, false, onlyTaking);
                case BISHOP -> walk(moves, from, DIAGONAL, true, onlyTaking);
                case ROOK -> walk(moves, from, STRAIGHT, true, onlyTaking);
                case QUEEN -> walk(moves, from, ALL, true, onlyTaking);
                default -> {
                    walk(moves, from, ALL, false, onlyTaking);
                    if (!onlyTaking) {
                        castle(moves, from);
                    }
                }
            }
        }
        return moves;
    }

    private void walk(List<Integer> moves, int from, int[][] directions, boolean far, boolean onlyTaking) {
        for (int[] direction : directions) {
            int x = from % 8 + direction[0];
            int y = from / 8 + direction[1];
            while (x >= 0 && x < 8 && y >= 0 && y < 8) {
                int to = y * 8 + x;
                int owner = owner(cells[to]);
                if (owner == side) {
                    break;
                }
                if (owner != NOBODY || !onlyTaking) {
                    moves.add(move(from, to, 0));
                }
                if (owner != NOBODY || !far) {
                    break;
                }
                x += direction[0];
                y += direction[1];
            }
        }
    }

    private void pawn(List<Integer> moves, int from, boolean onlyTaking) {
        int forward = side == 0 ? -8 : 8;
        int x = from % 8;
        int ahead = from + forward;
        if (ahead < 0 || ahead > 63) {
            return;
        }
        if (cells[ahead] == 0 && (!onlyTaking || ahead / 8 == 0 || ahead / 8 == 7)) {
            pawnTo(moves, from, ahead);
            if (!onlyTaking && from / 8 == (side == 0 ? 6 : 1) && cells[ahead + forward] == 0) {
                moves.add(move(from, ahead + forward, 0));
            }
        }
        for (int dx = -1; dx <= 1; dx += 2) {
            int to = ahead + dx;
            if (x + dx >= 0 && x + dx < 8 && (owner(cells[to]) == 1 - side || to == passed)) {
                pawnTo(moves, from, to);
            }
        }
    }

    private static void pawnTo(List<Integer> moves, int from, int to) {
        if (to / 8 == 0 || to / 8 == 7) {
            for (int piece = QUEEN; piece >= KNIGHT; piece--) {
                moves.add(move(from, to, piece));
            }
        } else {
            moves.add(move(from, to, 0));
        }
    }

    private void castle(List<Integer> moves, int from) {
        int home = side == 0 ? 60 : 4;
        int rights = castling >> side * 2;
        if (from != home || (rights & 3) == 0 || isAttacked(home, 1 - side)) {
            return;
        }
        if ((rights & 1) != 0 && cells[home + 1] == 0 && cells[home + 2] == 0 && !isAttacked(home + 1, 1 - side)) {
            moves.add(move(home, home + 2, 0));
        }
        if ((rights & 2) != 0 && cells[home - 1] == 0 && cells[home - 2] == 0 && cells[home - 3] == 0 && !isAttacked(home - 1, 1 - side)) {
            moves.add(move(home, home - 2, 0));
        }
    }

    private int king(int owner) {
        for (int cell = 0; cell < 64; cell++) {
            if (cells[cell] == KING + owner * BLACK) {
                return cell;
            }
        }
        throw new IllegalStateException("No king");
    }

    private boolean isAttacked(int cell, int by) {
        int x = cell % 8;
        int y = cell / 8;
        int offset = by * BLACK;
        // A pawn of side 0 moves up, so it stands one row below what it attacks.
        int row = y + (by == 0 ? 1 : -1);
        for (int dx = -1; dx <= 1; dx += 2) {
            if (at(x + dx, row) == PAWN + offset) {
                return true;
            }
        }
        for (int[] jump : JUMPS) {
            if (at(x + jump[0], y + jump[1]) == KNIGHT + offset) {
                return true;
            }
        }
        for (int i = 0; i < 8; i++) {
            int dx = ALL[i][0];
            int dy = ALL[i][1];
            int slider = i < 4 ? ROOK : BISHOP;
            for (int step = 1; step < 8; step++) {
                int piece = at(x + dx * step, y + dy * step);
                if (piece == 0) {
                    continue;
                }
                if (piece == slider + offset || piece == QUEEN + offset || step == 1 && piece == KING + offset) {
                    return true;
                }
                break;
            }
        }
        return false;
    }

    /** -1 outside the board. */
    private int at(int x, int y) {
        return x < 0 || x > 7 || y < 0 || y > 7 ? -1 : cells[y * 8 + x];
    }

    @Override
    public void play(int move) {
        if (!moves().contains(move)) {
            throw new IllegalArgumentException("Move " + move + " is not allowed");
        }
        apply(move);
        history.add(key());
    }

    private void apply(int move) {
        int from = from(move);
        int to = to(move);
        int piece = cells[from];
        took = cells[to] != 0;
        cells[to] = promotion(move) == 0 ? (byte) piece : (byte) (promotion(move) + side * BLACK);
        cells[from] = 0;
        int next = -1;
        if (kind(piece) == PAWN) {
            if (to == passed) {
                cells[to + (side == 0 ? 8 : -8)] = 0;
                took = true;
            } else if (Math.abs(to - from) == 16) {
                next = (from + to) / 2;
            }
        } else if (kind(piece) == KING && Math.abs(to - from) == 2) {
            int rook = to > from ? from + 3 : from - 4;
            cells[(from + to) / 2] = cells[rook];
            cells[rook] = 0;
        }
        castling &= ~(lostRights(from) | lostRights(to));
        quiet = took || kind(piece) == PAWN ? 0 : quiet + 1;
        passed = next;
        side = 1 - side;
        legal = null;
    }

    private static int lostRights(int cell) {
        return switch (cell) {
            case 60 -> 3;
            case 63 -> 1;
            case 56 -> 2;
            case 4 -> 12;
            case 7 -> 4;
            case 0 -> 8;
            default -> 0;
        };
    }

    // ---- end of the game -------------------------------------------------------------------------------------------

    @Override
    public boolean isOver() {
        return moves().isEmpty();
    }

    @Override
    public int winner() {
        return !isDraw() && moves().isEmpty() && isCheck() ? 1 - side : NOBODY;
    }

    private boolean isDraw() {
        String now = history.isEmpty() ? "" : history.get(history.size() - 1);
        return quiet >= 100 || history.stream().filter(now::equals).count() >= 3 || hasTooFewPieces();
    }

    /** Nobody can win with bare kings, or with a single knight or bishop. */
    private boolean hasTooFewPieces() {
        int light = 0;
        for (byte piece : cells) {
            int kind = kind(piece);
            if (kind == PAWN || kind == ROOK || kind == QUEEN) {
                return false;
            }
            light += kind == KNIGHT || kind == BISHOP ? 1 : 0;
        }
        return light < 2;
    }

    @Override
    public boolean isCheck() {
        return isAttacked(king(side), 1 - side);
    }

    @Override
    public boolean tookPiece() {
        return took;
    }

    @Override
    public byte[] cells() {
        return cells.clone();
    }

    // ---- her thoughts ----------------------------------------------------------------------------------------------

    private static final class Counter {
        private int positions;
    }

    @Override
    public int think(RandomGenerator random) {
        List<Integer> moves = sorted(legalMoves());
        Counter counter = new Counter();
        int best = moves.get(0);
        int bestScore = Integer.MIN_VALUE;
        for (int move : moves) {
            ChessBoard next = child();
            next.apply(move);
            // A little carelessness, otherwise every game would be the same.
            int score = -next.search(DEPTH - 1, -MATE * 2, bestScore == Integer.MIN_VALUE ? MATE * 2 : -bestScore + 40, counter) + random.nextInt(25);
            if (score > bestScore) {
                best = move;
                bestScore = score;
            }
        }
        return best;
    }

    /** Value for the side whose turn it is. */
    private int search(int depth, int alpha, int beta, Counter counter) {
        counter.positions++;
        boolean calm = depth <= 0;
        if (calm) {
            int now = estimate();
            if (now >= beta || counter.positions > LIMIT || depth < -4) {
                return now;
            }
            alpha = Math.max(alpha, now);
        }
        boolean moved = false;
        for (int move : sorted(candidates(calm))) {
            ChessBoard next = child();
            next.apply(move);
            if (next.isAttacked(next.king(side), 1 - side)) {
                continue;
            }
            moved = true;
            alpha = Math.max(alpha, -next.search(depth - 1, -beta, -alpha, counter));
            if (alpha >= beta) {
                return alpha;
            }
        }
        if (!moved && !calm) {
            return isCheck() ? -MATE - depth : 0;
        }
        return alpha;
    }

    /** Big pieces taken by small ones first. */
    private List<Integer> sorted(List<Integer> moves) {
        moves.sort(Comparator.comparingInt(move -> {
            int taken = kind(cells[to(move)]);
            return -(taken == 0 ? 0 : VALUE[taken] * 10 - VALUE[kind(cells[from(move)])] + 1000) - VALUE[promotion(move)];
        }));
        return moves;
    }

    /** Material, and pieces that stand in the middle. */
    private int estimate() {
        int score = 0;
        int heavy = 0;
        for (byte piece : cells) {
            heavy += kind(piece) > PAWN ? VALUE[kind(piece)] : 0;
        }
        for (int cell = 0; cell < 64; cell++) {
            int piece = cells[cell];
            if (piece == 0) {
                continue;
            }
            int kind = kind(piece);
            int owner = owner(piece);
            int x = cell % 8;
            // Rows seen from the owner: 0 is the row at home.
            int row = owner == 0 ? 7 - cell / 8 : cell / 8;
            int middle = 6 - Math.abs(2 * x - 7) / 2 - Math.abs(2 * row - 7) / 2;
            int value = VALUE[kind] + switch (kind) {
                case PAWN -> row * row + (x == 3 || x == 4 ? row * 5 : 0);
                case KNIGHT -> middle * 9 - 20;
                case BISHOP -> middle * 5 - (row == 0 ? 10 : 0);
                case ROOK -> row == 6 ? 20 : 0;
                case QUEEN -> middle * 2;
                default -> heavy > 2600 ? (row == 0 && (x < 3 || x > 5) ? 35 : -row * 20) : middle * 8;
            };
            score += owner == side ? value : -value;
        }
        return score;
    }

    private ChessBoard child() {
        ChessBoard copy = new ChessBoard(cells.clone(), List.of());
        copy.side = side;
        copy.castling = castling;
        copy.passed = passed;
        copy.quiet = quiet;
        return copy;
    }

    @Override
    public ChessBoard copy() {
        ChessBoard copy = new ChessBoard(Arrays.copyOf(cells, 64), new ArrayList<>(history));
        copy.side = side;
        copy.castling = castling;
        copy.passed = passed;
        copy.quiet = quiet;
        copy.took = took;
        return copy;
    }
}
