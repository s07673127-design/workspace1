package com.modpackoptimizer.fix;

import java.util.Map;
import java.util.Queue;
import java.util.WeakHashMap;
import net.minecraft.world.entity.Entity;

/**
 * Minecraft Comes Alive puts its own villager in the place of each one that new land brings along. The land is often not
 * finished at that moment, and the whole server stood still until it was. Here such a villager waits in the queue instead.
 */
public final class Newcomers {
    /** Half a minute; then it is done as without this mod, so that nobody gets lost. */
    private static final int MOST_TICKS = 600;
    private static final Map<Entity, Integer> WAITING = new WeakHashMap<>();

    public static Object next(Queue<Object> queue) {
        Object first = queue.poll();
        if (!(first instanceof Entity entity) || ready(entity) || WAITING.merge(entity, 1, Integer::sum) > MOST_TICKS) {
            if (first != null) {
                WAITING.remove(first);
            }
            return first;
        }
        queue.add(first);
        return null;
    }

    private static boolean ready(Entity entity) {
        return entity.level().getChunkSource().getChunkNow(entity.getBlockX() >> 4, entity.getBlockZ() >> 4) != null;
    }

    private Newcomers() {}
}
