package com.endcataclysm.event;

/**
 * Choreography of the supernova. Every curve is a continuous function of the event's progress, which keeps all clients
 * in step and lets a late joiner drop into the right moment.
 */
public final class SupernovaTimeline {
    public enum Phase { PREPARATION, FORMATION, EXPANSION, SUPERNOVA, AFTERMATH }

    public static final float FORMATION_START = 0.18F;
    public static final float EXPANSION_START = 0.42F;
    public static final float BLAST = 0.66F;
    public static final float AFTERMATH_START = 0.76F;
    private static final float COLLAPSE_START = 0.635F;

    private SupernovaTimeline() {
    }

    public static Phase phase(float p) {
        if (p < FORMATION_START) {
            return Phase.PREPARATION;
        }
        if (p < EXPANSION_START) {
            return Phase.FORMATION;
        }
        if (p < BLAST) {
            return Phase.EXPANSION;
        }
        return p < AFTERMATH_START ? Phase.SUPERNOVA : Phase.AFTERMATH;
    }

    public static int blastTick(int duration) {
        return Math.round(duration * BLAST);
    }

    /** How strongly the End sky is darkened. */
    public static float darkness(float p) {
        if (p < BLAST) {
            return 0.88F * ramp(p, 0.0F, FORMATION_START) * (1.0F - 0.45F * ramp(p, EXPANSION_START, BLAST));
        }
        return 0.484F * (1.0F - ramp(p, BLAST, 1.0F));
    }

    /** Radius of the star's disc on a sky sphere of radius 100. */
    public static float starRadius(float p) {
        if (p < FORMATION_START) {
            return mix(0.3F, 1.2F, ramp(p, 0.0F, FORMATION_START));
        }
        if (p < EXPANSION_START) {
            return mix(1.2F, 7.0F, ramp(p, FORMATION_START, EXPANSION_START));
        }
        if (p < COLLAPSE_START) {
            return mix(7.0F, 21.0F, ramp(p, EXPANSION_START, COLLAPSE_START));
        }
        if (p < BLAST) {
            return mix(21.0F, 4.0F, ramp(p, COLLAPSE_START, BLAST));
        }
        return mix(4.0F, 46.0F, easeOut(section(p, BLAST, AFTERMATH_START)));
    }

    public static float starBrightness(float p) {
        if (p < BLAST) {
            return ramp(p, 0.03F, FORMATION_START) * mix(0.45F, 1.0F, ramp(p, FORMATION_START, EXPANSION_START));
        }
        return 1.0F - ramp(p, BLAST + 0.01F, AFTERMATH_START + 0.06F);
    }

    /** Overall violet radiance of sky and fog. */
    public static float skyGlow(float p) {
        if (p < BLAST) {
            return 0.55F * ramp(p, EXPANSION_START, COLLAPSE_START);
        }
        return p < BLAST + 0.01F ? mix(0.55F, 1.0F, section(p, BLAST, BLAST + 0.01F))
                : 1.0F - ramp(p, BLAST + 0.03F, 0.96F);
    }

    /** The coloured remnant left behind by the explosion. */
    public static float nebula(float p) {
        return ramp(p, BLAST + 0.01F, AFTERMATH_START) * (1.0F - ramp(p, 0.84F, 1.0F));
    }

    /** Flash of the explosion, 0..1, as a function of ticks since the blast. */
    public static float flash(float ticksSinceBlast) {
        if (ticksSinceBlast <= 0.0F) {
            return 0.0F;
        }
        return ticksSinceBlast < 4.0F ? ticksSinceBlast / 4.0F : (float) Math.exp(-(ticksSinceBlast - 4.0F) / 38.0F);
    }

    /** Multiplier for all other ambience: falls to near silence before the blast and recovers in the aftermath. */
    public static float ambience(float p) {
        return 1.0F - 0.92F * ramp(p, 0.0F, FORMATION_START) * (1.0F - ramp(p, AFTERMATH_START, 0.99F));
    }

    public static float section(float value, float from, float to) {
        return Math.max(0.0F, Math.min(1.0F, (value - from) / (to - from)));
    }

    /** Smoothstep between two progress values. */
    public static float ramp(float value, float from, float to) {
        float t = section(value, from, to);
        return t * t * (3.0F - 2.0F * t);
    }

    private static float easeOut(float t) {
        float inverse = 1.0F - t;
        return 1.0F - inverse * inverse * inverse;
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
