package com.modpackoptimizer.fix;

import com.modpackoptimizer.ModpackOptimizer;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;

/**
 * Starting the game and making a world leave more than a gigabyte of waste, which Java keeps for as long as it has room
 * up to its limit, also when the computer has none. Cleaning up all of it stops the game for about a second, so that is
 * done only where the player waits anyway: in the main menu, at the end of a loading screen and in the pause menu.
 */
public final class TidyUp {
    private static final long LEAST_WASTE = 400L << 20;
    private static final long REST_MILLIS = 5 * 60_000L;

    private static long after = -1;
    private static long next;

    private TidyUp() {}

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener((ScreenEvent.Init.Post event) -> {
            if (event.getScreen() instanceof TitleScreen || event.getScreen() instanceof PauseScreen) {
                tidy(false);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((ScreenEvent.Closing event) -> {
            if (event.getScreen() instanceof ReceivingLevelScreen) {
                tidy(true);
            }
        });
    }

    /** @param waited the player has just waited for a world, where the rest between two times does not count */
    private static void tidy(boolean waited) {
        MemoryPoolMXBean old = ManagementFactory.getMemoryPoolMXBeans().stream()
                .filter(pool -> pool.getType() == MemoryType.HEAP && pool.getName().equals("G1 Old Gen")).findFirst().orElse(null);
        long now = System.nanoTime() / 1_000_000L;
        if (old == null || !worth(old.getUsage().getUsed(), after) || after >= 0 && !waited && now < next) {
            return;
        }
        long before = Runtime.getRuntime().totalMemory();
        System.gc();
        after = old.getUsage().getUsed();
        next = now + REST_MILLIS;
        ModpackOptimizer.LOG.info("Tidied up the memory in {} ms: Java takes {} MB, before {} MB",
                System.nanoTime() / 1_000_000L - now, Runtime.getRuntime().totalMemory() >> 20, before >> 20);
    }

    /** @param after how much was in use after the last time, or -1 for never */
    public static boolean worth(long used, long after) {
        return after < 0 || used - after >= LEAST_WASTE;
    }
}
