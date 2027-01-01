package com.livingcape;

import org.joml.Matrix4d;
import org.joml.Vector3d;

/**
 * A piece of cloth of small weights that are held together by threads of fixed length. It hangs from the shoulders, is pulled by
 * gravity and air, and cannot enter the boxes of the body. Lengths are in blocks; the y axis of a body part points down.
 */
public final class Cloth {
    public static final int COLUMNS = 5;
    public static final int ROWS = 9;
    public static final int COUNT = COLUMNS * ROWS;
    private static final double PIXEL = 1 / 16.0;
    private static final double WIDE = 10 * PIXEL / (COLUMNS - 1);
    private static final double LONG = 16 * PIXEL / (ROWS - 1);
    private static final int ROUNDS = 7;
    /** How far below the shoulders each part has to stay at least, compared to its place on a hanging cape: lifts up to about 70 degrees. */
    private static final double LEAST_DROP = 0.33;
    private static final double LONGEST_STEP = 1 / 70.0;

    /** A part of the body: nothing may be between its front and {@code back}, inside of the given sides. Numbers in its own space. */
    public record Box(Matrix4d toWorld, Matrix4d fromWorld, double side, double top, double bottom, double front, double back) {
        public static Box of(Matrix4d toWorld, double side, double top, double bottom, double front, double back) {
            return new Box(toWorld, new Matrix4d(toWorld).invert(), side * PIXEL, top * PIXEL, bottom * PIXEL, front * PIXEL, back * PIXEL);
        }
    }

    /** What is around the cloth at the moment. */
    public static final class Air {
        public final Vector3d wind = new Vector3d();
        public double gravity = 11;
        /** How strongly the air holds the cloth back. */
        public double drag = 2.1;
        /** Height of the ground below each weight. */
        public final double[] floor = new double[COUNT];
    }

    public final Vector3d[] places = new Vector3d[COUNT];
    private final Vector3d[] speeds = new Vector3d[COUNT];
    private final Vector3d[] before = new Vector3d[COUNT];
    private final Vector3d[] hooks = new Vector3d[COLUMNS];
    private final Vector3d local = new Vector3d();
    private double scale = 1;

    public Cloth() {
        for (int i = 0; i < COUNT; i++) {
            places[i] = new Vector3d();
            speeds[i] = new Vector3d();
            before[i] = new Vector3d();
        }
        for (int i = 0; i < COLUMNS; i++) {
            hooks[i] = new Vector3d();
        }
    }

    /** Where a weight of the top row is fixed, in the space of the body. The corners lie a bit forward on the shoulders. */
    private static Vector3d hook(int column, double back, Vector3d out) {
        double x = (column / (double) (COLUMNS - 1) - 0.5) * 2;
        return out.set(x * 4.8 * PIXEL, 0.2 * PIXEL, (back - 0.7 * x * x) * PIXEL);
    }

    /** Hangs straight down the back. */
    public void reset(Matrix4d body, double back) {
        scale = body.transformDirection(new Vector3d(1, 0, 0)).length();
        for (int i = 0; i < COUNT; i++) {
            int row = i / COLUMNS;
            hook(i % COLUMNS, back, local);
            local.y += row * LONG;
            local.z += row * 0.1 * PIXEL;
            body.transformPosition(local, places[i]);
            speeds[i].zero();
            if (row == 0) {
                hooks[i].set(places[i]);
            }
        }
    }

    /** Distance that the shoulders have moved since the last step. */
    public double moved(Matrix4d body, double back) {
        return body.transformPosition(hook(COLUMNS / 2, back, local)).distance(hooks[COLUMNS / 2]);
    }

    public void step(double seconds, Matrix4d body, double back, Box[] boxes, Air air) {
        int steps = Math.max(1, (int) Math.ceil(seconds / LONGEST_STEP));
        double h = seconds / steps;
        scale = body.transformDirection(new Vector3d(1, 0, 0)).length();
        Vector3d[] goals = new Vector3d[COLUMNS];
        for (int c = 0; c < COLUMNS; c++) {
            goals[c] = body.transformPosition(hook(c, back, new Vector3d()));
        }
        // Whoever stands has their cape behind them: a sudden stop must not throw it over the head.
        boolean upright = body.transformDirection(new Vector3d(0, 1, 0)).normalize().y < -0.5;
        Matrix4d toBody = new Matrix4d(body).invert();
        for (int s = 1; s <= steps; s++) {
            for (int i = 0; i < COUNT; i++) {
                before[i].set(places[i]);
                if (i < COLUMNS) {
                    hooks[i].lerp(goals[i], 1.0 / (steps - s + 1));
                    places[i].set(hooks[i]);
                    continue;
                }
                Vector3d speed = speeds[i];
                double hold = 1 - Math.exp(-air.drag * h);
                speed.x += (air.wind.x - speed.x) * hold;
                speed.y += (air.wind.y - speed.y) * hold - air.gravity * h;
                speed.z += (air.wind.z - speed.z) * hold;
                places[i].fma(h, speed);
            }
            for (int round = 0; round < ROUNDS; round++) {
                threads();
                for (int i = COLUMNS; i < COUNT; i++) {
                    if (upright) {
                        toBody.transformPosition(places[i], local);
                        double least = i / COLUMNS * LONG * LEAST_DROP;
                        double behind = (back - 1) * PIXEL;
                        if (local.y < least || local.z < behind) {
                            local.y = Math.max(local.y, least);
                            local.z = Math.max(local.z, behind);
                            body.transformPosition(local, places[i]);
                        }
                    }
                    push(places[i], boxes);
                    if (places[i].y < air.floor[i]) {
                        places[i].y = air.floor[i];
                    }
                }
            }
            for (int i = COLUMNS; i < COUNT; i++) {
                // Never longer than the cloth is.
                int row = i / COLUMNS;
                Vector3d hook = hooks[i % COLUMNS];
                double longest = row * LONG * scale * 1.02;
                double far = places[i].distance(hook);
                if (far > longest) {
                    places[i].sub(hook).mul(longest / far).add(hook);
                }
                speeds[i].set(places[i]).sub(before[i]).div(h);
                // Cloth swallows its own trembling: each weight moves a little like its neighbours.
                speeds[i].lerp(speeds[i - COLUMNS], Math.min(0.5, 6 * h));
                double fast = speeds[i].length();
                if (fast > 25) {
                    speeds[i].mul(25 / fast);
                }
                if (places[i].y <= air.floor[i] + 1e-4) {
                    speeds[i].mul(Math.exp(-12 * h));
                }
            }
        }
    }

    private void threads() {
        for (int row = 0; row < ROWS; row++) {
            for (int c = 0; c < COLUMNS; c++) {
                int i = row * COLUMNS + c;
                if (row > 0) {
                    thread(i - COLUMNS, i, LONG, 1, false);
                }
                if (c > 0) {
                    thread(i - 1, i, WIDE, 1, false);
                }
                double diagonal = Math.sqrt(WIDE * WIDE + LONG * LONG);
                if (row > 0 && c > 0) {
                    thread(i - COLUMNS - 1, i, diagonal, 0.6, false);
                }
                if (row > 0 && c < COLUMNS - 1) {
                    thread(i - COLUMNS + 1, i, diagonal, 0.6, false);
                }
                // Against sharp folds.
                if (row > 1) {
                    thread(i - 2 * COLUMNS, i, 2 * LONG * 0.96, 0.25, true);
                }
                if (c > 1) {
                    thread(i - 2, i, 2 * WIDE * 0.95, 0.35, true);
                }
            }
        }
    }

    private void thread(int a, int b, double length, double strength, boolean onlyPush) {
        Vector3d from = places[a];
        Vector3d to = places[b];
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        double now = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double want = length * scale;
        if (now < 1e-6 || onlyPush && now >= want) {
            return;
        }
        // The top row is fixed.
        double first = a < COLUMNS ? 0 : 0.5;
        double second = b < COLUMNS ? 0 : a < COLUMNS ? 1 : 0.5;
        double change = (now - want) / now * strength;
        from.add(dx * change * first, dy * change * first, dz * change * first);
        to.sub(dx * change * second, dy * change * second, dz * change * second);
    }

    private void push(Vector3d place, Box[] boxes) {
        for (Box box : boxes) {
            box.fromWorld.transformPosition(place, local);
            if (Math.abs(local.x) < box.side && local.y > box.top && local.y < box.bottom && local.z < box.back && local.z > box.front) {
                local.z = box.back;
                box.toWorld.transformPosition(local, place);
            }
        }
    }
}
