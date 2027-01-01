package com.modpackoptimizer.fix;

import com.modpackoptimizer.Settings;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;

import java.util.function.Consumer;
import java.util.function.LongFunction;
import java.util.function.Predicate;

/**
 * The finished terrain tiles of UltraTerraForged, the ones used last at the end. A tile takes about 4.7 MB and the mod
 * keeps up to 256 of them, over 1 GB. When there is no more room, the tile that nobody has used for the longest time goes;
 * whoever still holds it can go on using it, and it is worked out again when it is needed after all.
 */
public class UsedLast<T> {
    /** Up to this many a player and the edge of their view need at once. */
    private static final int LEAST = 32;
    private static final int MOST = 256;
    private final int capacity;
    private final Long2ObjectLinkedOpenHashMap<T> map = new Long2ObjectLinkedOpenHashMap<>();

    public UsedLast(int capacity) {
        this.capacity = capacity;
    }

    /** One tile for every 128 MB of Java's memory: 32 tiles, 150 MB, with 4 GB. */
    public static int limit(int setting, long heap) {
        return setting > 0 ? setting : (int) Math.max(LEAST, Math.min(MOST, heap >> 27));
    }

    public static int limit() {
        return limit(Settings.UTF_TILES, Runtime.getRuntime().maxMemory());
    }

    public synchronized int size() {
        return map.size();
    }

    public synchronized void clear() {
        map.clear();
    }

    public synchronized void remove(long key) {
        map.remove(key);
    }

    public void remove(long key, Consumer<T> consumer) {
        T old;
        synchronized (this) {
            old = map.remove(key);
        }
        if (old != null) {
            consumer.accept(old);
        }
    }

    public synchronized int removeIf(Predicate<T> predicate) {
        int before = map.size();
        map.values().removeIf(predicate);
        return before - map.size();
    }

    public synchronized void put(long key, T value) {
        map.putAndMoveToLast(key, value);
    }

    public synchronized T get(long key) {
        return map.getAndMoveToLast(key);
    }

    public synchronized T computeIfAbsent(long key, LongFunction<T> function) {
        T value = map.getAndMoveToLast(key);
        if (value == null) {
            while (map.size() >= capacity) {
                map.removeFirst();
            }
            value = function.apply(key);
            map.putAndMoveToLast(key, value);
        }
        return value;
    }
}
