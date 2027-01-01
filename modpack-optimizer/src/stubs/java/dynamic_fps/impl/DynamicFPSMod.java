package dynamic_fps.impl;

import dynamic_fps.impl.feature.state.WindowObserver;

public class DynamicFPSMod {
    public static WindowObserver getWindow() {
        throw new AssertionError();
    }

    public static void onStatusChanged(boolean userInitiated) {
        throw new AssertionError();
    }

    public static PowerState powerState() {
        throw new AssertionError();
    }

    public static boolean isForcingLowFPS() {
        throw new AssertionError();
    }
}
