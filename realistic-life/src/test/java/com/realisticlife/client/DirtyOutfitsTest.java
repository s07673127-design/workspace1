package com.realisticlife.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DirtyOutfitsTest {
    private static final int CLOTH = 0xFFE0E0E0;

    private static int stained(int stage) {
        int count = 0;
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                count += DirtyOutfits.stain(CLOTH, x, y, stage) != CLOTH ? 1 : 0;
            }
        }
        return count;
    }

    @Test
    void everyStageIsDirtierThanTheOneBefore() {
        assertEquals(0, stained(1));
        for (int stage = 2; stage <= 5; stage++) {
            assertTrue(stained(stage) > stained(stage - 1) + 300, "stage " + stage + ": " + stained(stage));
        }
    }

    @Test
    void emptyPlacesStayEmptyAndClothStaysOpaque() {
        for (int x = 0; x < 64; x++) {
            assertEquals(0x00123456, DirtyOutfits.stain(0x00123456, x, 3, 5));
            assertEquals(0xFF, DirtyOutfits.stain(CLOTH, x, 3, 5) >>> 24);
        }
    }
}
