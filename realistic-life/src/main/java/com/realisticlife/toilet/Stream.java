package com.realisticlife.toilet;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Path of the stream during a urination. The server uses it to find the place that gets wet and every client to draw
 * it, so both always agree.
 *
 * @param points from the player to the place where the stream ends
 * @param hit    the block or fluid that was hit, null if there is nothing within reach
 */
public record Stream(List<Vec3> points, @Nullable BlockHitResult hit) {
    private static final int STEPS = 12;
    private static final double FALL = 8.0;
    /** Looking down this far aims right in front of the feet, looking up this far reaches the full range. */
    private static final float NEAR_PITCH = 60.0F;
    private static final float FAR_PITCH = -10.0F;

    /** Horizontal distance chosen by looking up or down. Only characters that can aim use the full range. */
    public static double distance(boolean aims, float pitch, double range) {
        double near = Math.min(0.35, range);
        return aims ? Mth.clampedLerp(near, range, (NEAR_PITCH - pitch) / (NEAR_PITCH - FAR_PITCH)) : near;
    }

    /** @param feet position of the player, @param scale size of the drawn figure, 1 on the server */
    public static Stream trace(Player player, Vec3 feet, float yaw, float pitch, ToiletPose pose, boolean aims,
                               double range, float scale) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, yaw);
        double distance = distance(aims, pitch, range);
        double height = Math.max(0.22, 0.74 - pose.drop(ToiletNeed.URINATION)) * scale;
        double start = Math.min(distance * 0.6, (pose == ToiletPose.SQUATTING ? 0.02 : 0.16) * scale);
        double rise = 0.3 * distance + (pose == ToiletPose.SITTING ? 0.45 : 0.1);

        List<Vec3> points = new ArrayList<>(STEPS + 2);
        Vec3 last = feet.add(0.0, height, 0.0);
        for (int i = 0; i <= STEPS + 1; i++) {
            Vec3 next;
            if (i <= STEPS) {
                double s = i / (double) STEPS;
                next = feet.add(forward.scale(Mth.lerp(s, start, distance)))
                        .add(0.0, height + rise * s - (height + rise) * s * s, 0.0);
            } else {
                // Over an edge: straight down, never further away than the range.
                next = last.add(0.0, -FALL, 0.0);
            }
            BlockHitResult hit = player.level().clip(new ClipContext(last, next, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.ANY, player));
            if (hit.getType() != HitResult.Type.MISS) {
                if (points.isEmpty()) {
                    points.add(last);
                }
                points.add(hit.getLocation());
                return new Stream(points, hit);
            }
            if (i == STEPS) {
                // The last step ends exactly on the ground, so look a little further for it.
                Vec3 below = next.add(0.0, -0.05, 0.0);
                BlockHitResult ground = player.level().clip(new ClipContext(next.add(0.0, 0.05, 0.0), below,
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
                if (ground.getType() != HitResult.Type.MISS) {
                    points.add(ground.getLocation());
                    return new Stream(points, ground);
                }
            }
            points.add(next);
            last = next;
        }
        return new Stream(points, null);
    }

    /** A point just in front of the hit face. */
    public Vec3 end() {
        Vec3 end = points.get(points.size() - 1);
        if (hit == null) {
            return end;
        }
        Direction face = hit.getDirection();
        return end.add(face.getStepX() * 0.05, face.getStepY() * 0.05, face.getStepZ() * 0.05);
    }
}
