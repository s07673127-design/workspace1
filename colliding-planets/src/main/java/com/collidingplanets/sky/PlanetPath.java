package com.collidingplanets.sky;

import org.joml.Vector3d;

/**
 * Where the planets stand and how large they look. Both depend on nothing but the countdown, so that every player in
 * every dimension sees the same sky. Directions use the axes of the world: north is -Z, east is +X.
 */
public final class PlanetPath {
    /** Both planets at one moment: unit directions and apparent radii in radians. */
    public record Pair(Vector3d a, Vector3d b, double radiusA, double radiusB) {
        /** The angle between the two edges. Negative when the planets overlap. */
        public double gap() {
            return a.angle(b) - radiusA - radiusB;
        }

        /** The point of the sky between both edges. */
        public Vector3d middle() {
            double angle = a.angle(b);
            double t = angle < 1.0E-4 ? 0.5 : Smooth.clamp((radiusA + gap() / 2.0) / angle);
            return along(a, b, t);
        }
    }

    private static final double[] DAY = {1, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100};
    private static final double[] RADIUS = {0.12, 0.42, 1.5, 3.4, 6.0, 9.2, 13.2, 18.5, 25.5, 33.5, 41.0};
    private static final double SIZE_B = 0.9;
    /** Compass angle (0 north, 90 east) and height above the horizon. */
    private static final double[] AZIMUTH_A = {-97, -95, -92, -88, -85, -81, -77, -74, -70, -66, -62};
    private static final double[] HEIGHT_A = {19, 21, 24, 27, 30, 33, 35, 37, 39, 41, 43};
    private static final double[] AZIMUTH_B = {86, 84, 81, 78, 75, 72, 69, 66, 64, 61, 58};
    private static final double[] HEIGHT_B = {24, 26, 28, 30, 32, 34, 36, 37, 38, 39, 40};

    private PlanetPath() {
    }

    /** @param day from 1.0; days after the 100th keep the last position until the collision moves the planets */
    public static Pair at(double day) {
        double radius = Math.toRadians(Smooth.curve(day, DAY, RADIUS));
        return new Pair(
                direction(Smooth.curve(day, DAY, AZIMUTH_A), Smooth.curve(day, DAY, HEIGHT_A)),
                direction(Smooth.curve(day, DAY, AZIMUTH_B), Smooth.curve(day, DAY, HEIGHT_B)),
                radius, radius * SIZE_B);
    }

    /** The planets during the collision, at the given part (0 to 1) of the finale. */
    public static Pair during(double part) {
        Pair start = at(Countdown.exactDay(Countdown.FINALE_AT));
        double touch = start.a().angle(start.b()) - start.radiusA() - start.radiusB();
        double sink = (start.radiusA() + start.radiusB()) * 0.30;
        double closer = touch * Smooth.step(0.0, FinaleTimeline.CONTACT, part)
                + sink * Smooth.step(FinaleTimeline.CONTACT - 0.02, FinaleTimeline.BLAST + 0.12, part);
        double angle = start.a().angle(start.b());
        double share = closer / angle;
        return new Pair(along(start.a(), start.b(), share * 0.47), along(start.b(), start.a(), share * 0.53),
                start.radiusA(), start.radiusB());
    }

    public static Vector3d direction(double azimuthDegrees, double heightDegrees) {
        double a = Math.toRadians(azimuthDegrees);
        double h = Math.toRadians(heightDegrees);
        return new Vector3d(Math.sin(a) * Math.cos(h), Math.sin(h), -Math.cos(a) * Math.cos(h));
    }

    /** A point on the arc from one direction to another. */
    static Vector3d along(Vector3d from, Vector3d to, double t) {
        double angle = from.angle(to);
        if (angle < 1.0E-5) {
            return new Vector3d(from);
        }
        double s = Math.sin(angle);
        return new Vector3d(from).mul(Math.sin((1.0 - t) * angle) / s)
                .add(new Vector3d(to).mul(Math.sin(t * angle) / s)).normalize();
    }
}
