package com.realisticlife.clothing;

import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ContaminationTest {
    @Test
    void urinationPassesAllStagesInTenUses() {
        assertArrayEquals(new int[]{1, 2, 2, 2, 2, 3, 3, 3, 4, 4, 5},
                IntStream.rangeClosed(0, 10).map(n -> Contamination.stage(n, 10, 0, 5)).toArray());
    }

    @Test
    void defecationPassesAllStagesInFiveUses() {
        assertArrayEquals(new int[]{1, 2, 2, 3, 4, 5},
                IntStream.rangeClosed(0, 5).map(n -> Contamination.stage(0, 10, n, 5)).toArray());
    }

    @Test
    void countersAreIndependentAndTheDirtierOneDecides() {
        assertEquals(4, Contamination.stage(9, 10, 4, 5));
        assertEquals(4, Contamination.stage(1, 10, 4, 5));
        assertEquals(5, Contamination.stage(1, 10, 5, 5));
        assertEquals(5, Contamination.stage(12, 10, 0, 5));
    }
}
