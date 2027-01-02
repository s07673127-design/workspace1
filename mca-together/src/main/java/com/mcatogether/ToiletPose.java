package com.mcatogether;

import net.minecraft.util.Mth;

/** Angles of thighs and knees in the poses of the toilet; the feet stay on the ground where these put them. */
public record ToiletPose(float rightHip, float rightKnee, float rightApart, float leftHip, float leftKnee, float leftApart, float lean) {
    private static final ToiletPose[][] ALL = {
            // standing: one knee loose, legs apart, a little in the knees, legs apart and leaned back
            {new ToiletPose(0, 0, 0, -0.34F, 0.52F, 0.28F, 0), both(0, 0, 0.3F, 0), both(-0.28F, 0.42F, 0.25F, 0.1F), new ToiletPose(-0.3F, 0.46F, 0.25F, 0, 0, 0, -0.09F)},
            // hovering with hands on the knees, half down; deep: elbows on the knees, around the knees, chin in the hand, a hand on the ground
            {both(-1.12F, 1.42F, 0.22F, 0.62F), both(-1.45F, 1.8F, 0.3F, 0.4F), both(-1.72F, 2.02F, 0.5F, 0.3F), both(-1.95F, 2.2F, 0.12F, 0.34F),
                    new ToiletPose(-1.72F, 2.02F, 0.42F, -1.72F, 2.02F, 0.42F, 0.36F), new ToiletPose(-1.72F, 2.02F, 0.55F, -1.72F, 2.02F, 0.55F, 0.16F)},
            // on the toilet: hands beside the hips, chin in both hands, leaned back, hands on the belly
            {both(-0.95F, 1.0F, 0.16F, 0.32F), both(-0.95F, 1.0F, 0.3F, 0.58F), new ToiletPose(-0.95F, 0.55F, 0.12F, -0.95F, 1.0F, 0.12F, -0.06F), both(-0.95F, 1.05F, -0.06F, 0.5F)}};

    private static ToiletPose both(float hip, float knee, float apart, float lean) {
        return new ToiletPose(hip, knee, apart, hip, knee, apart, lean);
    }

    public static ToiletPose of(int detail) {
        ToiletPose[] some = ALL[Toilet.how(detail)];
        return some[Math.min(Toilet.pose(detail), some.length - 1)];
    }

    /** Height of the lower foot below the neck, in pixels. */
    public float reach(float blend, float lean) {
        return 12 * Mth.cos(lean) + Math.max(length(rightHip * blend, rightKnee * blend), length(leftHip * blend, leftKnee * blend));
    }

    private static float length(float hip, float knee) {
        return 6 * Mth.cos(hip) + 6 * Mth.cos(hip + knee) + 2 * Mth.abs(Mth.sin(hip + knee));
    }

    private static final double PIXEL = 0.9375 / 16;

    /** Height of the hips above the ground, for a figure of normal size. */
    public double hips() {
        return Math.max(length(rightHip, rightKnee), length(leftHip, leftKnee)) * PIXEL;
    }

    /** How far the hips are behind the feet: the body bends around the neck. */
    public double back() {
        return 12 * Mth.sin(lean) * PIXEL;
    }
}
