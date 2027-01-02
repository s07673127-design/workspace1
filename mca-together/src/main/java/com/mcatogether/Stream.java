package com.mcatogether;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The same stream as the player has in Realistic Life. The server finds the place that gets wet with it and every
 * client draws it, so both always agree.
 */
public record Stream(List<Vec3> points, @Nullable BlockHitResult hit) {
    private static final int STEPS = 12;

    /** How far this villager reaches. */
    public static double range(Entity npc) {
        return 0.95 + npc.getId() % 4 * 0.1;
    }

    /** 0 to 1: begins thin, runs, becomes weaker, and ends with a few short spurts. */
    public static float strength(float age, int length) {
        float begin = Math.min(40, length / 5F);
        float end = length - begin;
        if (age <= begin || age >= end) {
            return 0;
        }
        float in = Math.min(1, 0.25F + (age - begin) / 20);
        float out = Math.min(1, (end - age) / Math.min(70, length / 5F));
        if (out < 0.5F) {
            return Mth.sin(out * 38) > 0 ? 0.25F + out * 0.5F : 0;
        }
        return Math.min(in, out) * (0.94F + 0.06F * Mth.sin(age * 0.13F));
    }

    /** @param detail of the scene: begins at the hips of that pose, @param size of the figure compared to a normal player */
    public static Stream trace(Entity who, Vec3 feet, float yaw, int detail, float strength, float size) {
        Vec3 forward = Vec3.directionFromRotation(0, yaw);
        ToiletPose pose = ToiletPose.of(detail);
        boolean stands = Toilet.how(detail) == Toilet.STANDS;
        double height = Math.max(0.12, pose.hips() + (stands ? 0.04 : -0.02)) * size;
        double start = ((stands ? 0.14 : 0.05) - pose.back()) * size;
        double distance = stands ? Math.max(start + 0.1, range(who) * (0.45 + 0.55 * strength)) : start + 0.2 * size;
        double rise = stands ? (0.3 * distance + 0.1) * strength : 0;
        List<Vec3> points = new ArrayList<>(STEPS + 2);
        Vec3 last = feet.add(forward.scale(start)).add(0, height, 0);
        points.add(last);
        for (int i = 1; i <= STEPS + 1; i++) {
            double s = i / (double) STEPS;
            // Behind the last step there may be an edge: straight down.
            Vec3 next = i > STEPS ? last.add(0, -8, 0)
                    : feet.add(forward.scale(Mth.lerp(s, start, distance))).add(0, height + rise * s - (height + rise) * s * s, 0);
            BlockHitResult hit = who.level().clip(new ClipContext(last, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, who));
            if (hit.getType() != HitResult.Type.MISS) {
                points.add(hit.getLocation());
                return new Stream(points, hit);
            }
            if (i <= STEPS) {
                points.add(next);
                last = next;
            }
        }
        return new Stream(points, null);
    }

    /** A point just in front of the place that is hit. */
    public Vec3 end() {
        Vec3 end = points.get(points.size() - 1);
        return hit == null ? end : end.add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.05));
    }
}
