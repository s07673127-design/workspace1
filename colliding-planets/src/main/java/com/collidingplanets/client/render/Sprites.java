package com.collidingplanets.client.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** Puts flat shapes onto the inside of the sky. Everything is given in angles as seen from the player. */
final class Sprites {
    static final int METEOR = 0;
    static final int COMET = 1;
    static final int GLOW = 2;
    static final int ROCK = 3;
    private static final float FAR = 100.0F;

    /** Right and up around a direction. */
    record Frame(Vector3f forward, Vector3f right, Vector3f up) {
        static Frame of(Vector3f forward, Vector3f upwards) {
            Vector3f right = new Vector3f(forward).cross(upwards).normalize();
            return new Frame(forward, right, new Vector3f(right).cross(forward).normalize());
        }

        static Frame of(Vector3f forward) {
            return of(forward, Math.abs(forward.y) > 0.97F ? new Vector3f(0.0F, 0.0F, 1.0F) : new Vector3f(0.0F, 1.0F, 0.0F));
        }

        /** A direction as seen from the front: right, up, towards the viewer. */
        Vector3f local(Vector3f direction) {
            return new Vector3f(direction.dot(right), direction.dot(up), -direction.dot(forward));
        }

        /** The direction that lies this many radians to the right and above. */
        Vector3f at(double x, double y) {
            double length = Math.sqrt(x * x + y * y);
            if (length < 1.0E-6) {
                return new Vector3f(forward);
            }
            float s = (float) (Math.sin(length) / length);
            return new Vector3f(forward).mul((float) Math.cos(length)).add(new Vector3f(right).mul((float) x * s)).add(new Vector3f(up).mul((float) y * s));
        }
    }

    private Sprites() {
    }

    static Vector3f f(Vector3d v) {
        return new Vector3f((float) v.x, (float) v.y, (float) v.z);
    }

    /** A square around a direction. uv runs from -reach to reach, where 1 is the given radius. */
    static void disc(BufferBuilder buffer, Frame frame, double radius, float reach) {
        float half = (float) Math.tan(radius) * FAR * reach;
        for (int i = 0; i < 4; i++) {
            float x = i == 1 || i == 2 ? 1.0F : -1.0F;
            float y = i >= 2 ? 1.0F : -1.0F;
            Vector3f p = new Vector3f(frame.forward).mul(FAR).add(new Vector3f(frame.right).mul(x * half)).add(new Vector3f(frame.up).mul(y * half));
            buffer.vertex(p.x, p.y, p.z).uv(x * reach, y * reach).color(1.0F, 1.0F, 1.0F, 1.0F).endVertex();
        }
    }

    /** A glow or a rock. */
    static void spot(BufferBuilder buffer, int kind, Vector3f direction, double radius, float r, float g, float b, float a) {
        Frame frame = Frame.of(direction);
        float half = (float) Math.tan(radius) * FAR;
        for (int i = 0; i < 4; i++) {
            float x = i == 1 || i == 2 ? 1.0F : -1.0F;
            float y = i >= 2 ? 1.0F : -1.0F;
            Vector3f p = new Vector3f(frame.forward).mul(FAR).add(new Vector3f(frame.right).mul(x * half)).add(new Vector3f(frame.up).mul(y * half));
            buffer.vertex(p.x, p.y, p.z).uv((x + 1.0F) / 2.0F, across(kind, y)).color(r, g, b, a).endVertex();
        }
    }

    /**
     * A tail along the arc from tail to head.
     *
     * @param width half the width at the widest place, in radians
     */
    static void streak(BufferBuilder buffer, int kind, Vector3f tail, Vector3f head, double width, int segments, float r, float g, float b, float a) {
        Vector3d from = new Vector3d(tail.x, tail.y, tail.z);
        Vector3d to = new Vector3d(head.x, head.y, head.z);
        double angle = from.angle(to);
        if (angle < 1.0E-5) {
            return;
        }
        Vector3d side = new Vector3d(from).cross(to).normalize().mul(Math.tan(width) * FAR);
        for (int i = 0; i < segments; i++) {
            double t0 = (double) i / segments;
            double t1 = (double) (i + 1) / segments;
            Vector3d p0 = arc(from, to, angle, t0);
            Vector3d p1 = arc(from, to, angle, t1);
            corner(buffer, p0, side, -1.0F, (float) t0, kind, r, g, b, a);
            corner(buffer, p1, side, -1.0F, (float) t1, kind, r, g, b, a);
            corner(buffer, p1, side, 1.0F, (float) t1, kind, r, g, b, a);
            corner(buffer, p0, side, 1.0F, (float) t0, kind, r, g, b, a);
        }
    }

    private static Vector3d arc(Vector3d from, Vector3d to, double angle, double t) {
        double s = Math.sin(angle);
        return new Vector3d(from).mul(Math.sin((1.0 - t) * angle) / s).add(new Vector3d(to).mul(Math.sin(t * angle) / s)).mul(FAR);
    }

    private static void corner(BufferBuilder buffer, Vector3d p, Vector3d side, float y, float x, int kind, float r, float g, float b, float a) {
        buffer.vertex(p.x + side.x * y, p.y + side.y * y, p.z + side.z * y).uv(x, across(kind, y)).color(r, g, b, a).endVertex();
    }

    /** The second texture coordinate carries the kind too; the borders are kept inside its range. */
    private static float across(int kind, float y) {
        return kind * 2.0F + 0.5F + y * 0.4999F;
    }
}
