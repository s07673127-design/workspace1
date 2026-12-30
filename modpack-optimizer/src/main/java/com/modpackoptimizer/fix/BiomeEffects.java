package com.modpackoptimizer.fix;

import com.modpackoptimizer.ModpackOptimizer;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/**
 * Subtle Effects looks up the biome of about 1300 random blocks a tick, three times each, and only then rolls the dice.
 * Here one roll with the greatest chance comes first; the mod's own rolls are scaled so that each effect stays as likely.
 */
public final class BiomeEffects {
    private static double greatest = 1.0;
    private static long readAt = Long.MIN_VALUE;
    private static boolean broken;
    private static Level level;
    private static long biomeAt;
    private static Holder<Biome> biome;

    /** The greatest chance (0 to 1) of any effect, or 1 when it cannot be read. */
    public static double greatest(List<?> effects, long time) {
        if (!broken && (time < readAt || time - readAt >= 40L)) {
            readAt = time;
            double most = 0.0;
            try {
                for (Object effect : effects) {
                    Method chance = effect.getClass().getDeclaredMethod("chance");
                    chance.setAccessible(true);
                    Object setting = chance.invoke(effect);
                    Method get = setting.getClass().getMethod("get");
                    most = Math.max(most, ((Number) get.invoke(setting)).doubleValue() / 100.0);
                }
                greatest = Math.min(1.0, most);
            } catch (ReflectiveOperationException | RuntimeException e) {
                broken = true;
                greatest = 1.0;
                ModpackOptimizer.LOG.warn("Cannot read the chances of Subtle Effects; it runs as without this mod", e);
            }
        }
        return greatest;
    }

    public static double current() {
        return greatest;
    }

    /** The same block is asked for once per effect. */
    public static Holder<Biome> biome(Level where, BlockPos pos) {
        long key = pos.asLong();
        if (biome == null || level != where || biomeAt != key) {
            biome = where.getBiome(pos);
            level = where;
            biomeAt = key;
        }
        return biome;
    }

    public static void forget() {
        biome = null;
        level = null;
    }

    private BiomeEffects() {}
}
