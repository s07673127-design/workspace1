package com.endcataclysm.event;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.*;

class SupernovaTimelineTest {
    @Test
    void phasesRunInOrder() {
        int previous = 0;
        for (int i = 0; i <= 1000; i++) {
            int phase = SupernovaTimeline.phase(i / 1000F).ordinal();
            assertTrue(phase == previous || phase == previous + 1);
            previous = phase;
        }
        assertEquals(SupernovaTimeline.Phase.AFTERMATH.ordinal(), previous);
    }

    @Test
    void curvesAreContinuousAndBounded() {
        List<UnaryOperator<Float>> curves = List.of(SupernovaTimeline::darkness, SupernovaTimeline::starBrightness,
                SupernovaTimeline::skyGlow, SupernovaTimeline::nebula, SupernovaTimeline::ambience);
        for (UnaryOperator<Float> curve : curves) {
            float last = curve.apply(0F);
            for (int i = 1; i <= 20_000; i++) {
                float value = curve.apply(i / 20_000F);
                assertTrue(value >= -1e-4F && value <= 1.0001F);
                assertEquals(last, value, 0.01F, "jump at " + i / 20_000F);
                last = value;
            }
        }
        float last = SupernovaTimeline.starRadius(0F);
        for (int i = 1; i <= 20_000; i++) {
            float value = SupernovaTimeline.starRadius(i / 20_000F);
            assertEquals(last, value, 0.15F, "jump at " + i / 20_000F);
            last = value;
        }
    }

    @Test
    void skyReturnsToNormal() {
        assertEquals(0F, SupernovaTimeline.darkness(1F), 1e-3F);
        assertEquals(0F, SupernovaTimeline.skyGlow(1F), 1e-3F);
        assertEquals(0F, SupernovaTimeline.nebula(1F), 1e-3F);
        assertEquals(0F, SupernovaTimeline.starBrightness(1F), 1e-3F);
        assertEquals(1F, SupernovaTimeline.ambience(1F), 1e-3F);
        assertEquals(0F, SupernovaTimeline.flash(800F), 1e-3F);
    }
}
