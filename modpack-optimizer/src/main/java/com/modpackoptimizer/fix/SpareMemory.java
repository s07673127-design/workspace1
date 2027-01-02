package com.modpackoptimizer.fix;

import com.sun.management.HotSpotDiagnosticMXBean;
import java.lang.management.ManagementFactory;
import org.slf4j.LoggerFactory;

/**
 * Loading this many mods makes Java's memory grow to its limit, and Java keeps up to 70 % of it empty afterwards.
 * These two options, which Java lets a running program change, make it give more of that back to the system whenever
 * it cleans up. The limit (-Xmx) stays: the memory is taken again when needed. With -Xms Java never goes below that.
 * Not too tight either: with little room left Java cleans up again and again, which costs up to one processor core.
 */
public final class SpareMemory {
    private SpareMemory() {}

    public static boolean giveBack(int most) {
        try {
            HotSpotDiagnosticMXBean java = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
            int least = Integer.parseInt(java.getVMOption("MinHeapFreeRatio").getValue());
            if (Integer.parseInt(java.getVMOption("MaxHeapFreeRatio").getValue()) <= most) {
                return true;
            }
            java.setVMOption("MinHeapFreeRatio", "" + Math.min(least, most * 5 / 6));
            java.setVMOption("MaxHeapFreeRatio", "" + most);
            return true;
        } catch (RuntimeException | LinkageError e) { // another kind of Java
            LoggerFactory.getLogger("Modpack Optimizer").info("This Java does not let its spare memory be set: {}", e.toString());
            return false;
        }
    }
}
