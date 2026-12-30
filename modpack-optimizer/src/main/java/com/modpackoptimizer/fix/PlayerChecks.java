package com.modpackoptimizer.fix;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

/** The last answer of a costly check around an entity, kept while it stands in the same block. Server thread only. */
public final class PlayerChecks<T> {
    private static final class Answer<T> {
        T value;
        long pos;
        int tick;
        Object level;
    }

    private final Map<Entity, Answer<T>> answers = new WeakHashMap<>();
    private final int ticks;

    public PlayerChecks(int ticks) {
        this.ticks = ticks;
    }

    public T get(Entity entity, BlockPos pos, Supplier<T> check) {
        Answer<T> last = answers.get(entity);
        long key = pos.asLong();
        int now = entity.tickCount;
        if (last != null && last.pos == key && last.level == entity.level() && now >= last.tick && now - last.tick < ticks) {
            return last.value;
        }
        if (last == null) {
            answers.put(entity, last = new Answer<>());
        }
        last.value = check.get();
        last.pos = key;
        last.tick = now;
        last.level = entity.level();
        return last.value;
    }
}
