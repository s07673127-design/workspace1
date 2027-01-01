package com.modpackoptimizer.fix;

import dynamic_fps.impl.DynamicFPSMod;
import dynamic_fps.impl.PowerState;
import net.minecraftforge.fml.ModList;

/** Whether Dynamic FPS saves power on purpose: after a long time without input, or on the player's own key. */
final class DynamicFpsSaves {
    private static final boolean THERE = ModList.get().isLoaded("dynamic_fps");

    private DynamicFpsSaves() {}

    static boolean onPurpose() {
        return THERE && Apart.saves();
    }

    private static final class Apart {
        private static boolean saves() {
            return DynamicFPSMod.isForcingLowFPS() || DynamicFPSMod.powerState() == PowerState.ABANDONED;
        }
    }
}
