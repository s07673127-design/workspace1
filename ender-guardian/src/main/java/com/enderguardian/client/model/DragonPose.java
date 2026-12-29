package com.enderguardian.client.model;

/** All values the model needs for one frame. Weights run from 0 to 1, angles are radians, down and right are positive. */
public final class DragonPose {
    public float age;
    public float ground;
    public float walk;
    public float stride;
    public float speed;
    public float climb;
    public float pitch;
    public float roll;
    public float flap;
    public float lookYaw;
    public float lookPitch;
    public float reachPitch;
    public float mouth;

    public float roar;
    public float bite;
    public float reach;
    public float hold;
    public float gaze;
    public float heal;
    public float shield;
    public float sleep;
    public float sit;
    public float eat;
    public float play;
    public float playLick;
    /** She moves a doll from side to side, from -1 to 1, or up and down, from 0 to 1. */
    public float dollSwing;
    public float dollToss;
    public float hug;
    /** Asleep, both front limbs around the player. */
    public float cuddle;
    public float scold;
    /** Takes food from a hand, and how wide her mouth is open for it. */
    public float feed;
    public float gape;
    public float chew;
    public float gulp;
    /** Way of the bite along her neck, see {@link com.enderguardian.entity.Tasting}. */
    public float swallow;
    public float savour;
    public float spit;
    public float delight;
    public float ride;
    public float rest;
    public float dance;
    /** Ticks since the dance began; ten are one beat. */
    public float dancing;
    /** Way of the tongue from 0 to 1 and number of the lick, see {@link com.enderguardian.entity.Licks}. */
    public float stroke;
    public int lick;

    public float curious;
    public float happy;
    public float sad;
    public float angry;
    public float protective;
    public float bored;
    public float annoyed;
    public float tired;
    public float excited;

    /** Bends of the body during a turn, from the neck to the end of the tail. Only used by the boss. */
    public final float[] neckYaw = new float[6];
    public final float[] neckPitch = new float[6];
    public final float[] tailYaw = new float[10];
    public final float[] tailPitch = new float[10];
}
