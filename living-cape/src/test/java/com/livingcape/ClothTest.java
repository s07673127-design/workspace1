package com.livingcape;

import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ClothTest {
    private static final double BACK = 2.75;

    /** A player at x with the front towards +x; model space has y down and the back at +z. */
    private static Matrix4d body(double x, double bend) {
        return new Matrix4d().translation(x, 1.5, 0).rotateY(Math.toRadians(-90)).scale(-0.9375, -0.9375, 0.9375).rotateX(bend);
    }

    private static Cloth.Air calm() {
        Cloth.Air air = new Cloth.Air();
        Arrays.fill(air.floor, Double.NEGATIVE_INFINITY);
        return air;
    }

    private static void run(Cloth cloth, Cloth.Air air, double fps, double seconds, double speed, double bend) {
        for (double t = 0; t < seconds; t += 1 / fps) {
            Matrix4d body = body(speed * t, bend);
            cloth.step(1 / fps, body, BACK, new Cloth.Box[]{Cloth.Box.of(body, 5.6, 0, 24, -3, BACK)}, air);
            for (Vector3d place : cloth.places) {
                assertTrue(place.isFinite(), "broke");
            }
        }
    }

    private static double angle(Cloth cloth) {
        Vector3d top = cloth.places[2];
        Vector3d hem = cloth.places[Cloth.COUNT - 3];
        return Math.toDegrees(Math.atan2(Math.abs(hem.x - top.x), top.y - hem.y));
    }

    @Test
    void hangsStillWhenNothingMoves() {
        for (double fps : new double[]{12, 30, 144}) {
            Cloth cloth = new Cloth();
            cloth.reset(body(0, 0), BACK);
            run(cloth, calm(), fps, 4, 0, 0);
            Vector3d before = new Vector3d(cloth.places[Cloth.COUNT - 1]);
            run(cloth, calm(), fps, 0.2, 0, 0);
            assertTrue(before.distance(cloth.places[Cloth.COUNT - 1]) < 0.002, fps + " fps: trembles " + before.distance(cloth.places[Cloth.COUNT - 1]));
            assertTrue(angle(cloth) < 8, fps + " fps: hangs at " + angle(cloth));
        }
    }

    @Test
    void fliesBehindARunningPlayer() {
        for (double fps : new double[]{12, 30, 144}) {
            Cloth cloth = new Cloth();
            cloth.reset(body(0, 0), BACK);
            run(cloth, calm(), fps, 3, 5.6, 0);
            double angle = angle(cloth);
            assertTrue(cloth.places[Cloth.COUNT - 3].x < cloth.places[2].x, "flies forward");
            assertTrue(angle > 25 && angle < 75, fps + " fps: angle " + angle);
        }
    }

    @Test
    void neverEntersTheBodyOrStretches() {
        Cloth cloth = new Cloth();
        cloth.reset(body(0, 0), BACK);
        for (int i = 0; i < 400; i++) {
            Matrix4d body = body(0, 0.9 * Math.sin(i * 0.1));
            cloth.step(1 / 40.0, body, BACK, new Cloth.Box[]{Cloth.Box.of(body, 5.6, 0, 24, -3, BACK)}, calm());
            Matrix4d back = new Matrix4d(body).invert();
            for (int p = Cloth.COLUMNS; p < Cloth.COUNT; p++) {
                Vector3d local = back.transformPosition(new Vector3d(cloth.places[p]));
                assertTrue(local.z > (BACK - 0.6) / 16, "in the body: " + local + " at " + i);
                double length = cloth.places[p].distance(cloth.places[p % Cloth.COLUMNS]);
                assertTrue(length < 1.03 * 0.9375 * (p / Cloth.COLUMNS) / 8, "stretched to " + length);
            }
        }
    }

    @Test
    void suddenStopDoesNotThrowItOverTheHead() {
        for (double fps : new double[]{8, 30, 144}) {
            Cloth cloth = new Cloth();
            cloth.reset(body(0, 0), BACK);
            run(cloth, calm(), fps, 2, 8, 0);
            // Thrown back by a wall, the whole way at once.
            for (int i = 0; i < fps; i++) {
                Matrix4d body = body(14.5, 0);
                cloth.step(1 / fps, body, BACK, new Cloth.Box[]{Cloth.Box.of(body, 5.6, 0, 24, -3, BACK)}, calm());
                for (int p = Cloth.COLUMNS; p < Cloth.COUNT; p++) {
                    assertTrue(cloth.places[p].y < cloth.places[2].y + 0.03, fps + " fps: above the shoulders");
                    assertTrue(cloth.places[p].x < 14.5, fps + " fps: in front of the body");
                }
            }
        }
    }

    @Test
    void isCheap() {
        Cloth cloth = new Cloth();
        cloth.reset(body(0, 0), BACK);
        run(cloth, calm(), 60, 20, 4, 0);
        long start = System.nanoTime();
        run(cloth, calm(), 60, 20, 4, 0);
        double each = (System.nanoTime() - start) / 1200.0 / 1e6;
        System.out.println("one frame at 60 fps: " + each + " ms");
        assertTrue(each < 1, each + " ms for each frame");
    }
}
