package com.modpackoptimizer.fix;

import com.pandaismyname1.ultraterraforged.concurrent.cache.map.LongMap;

/** {@link UsedLast} in the form that UltraTerraForged asks for. */
public final class RecentTiles<T> extends UsedLast<T> implements LongMap<T> {
    public RecentTiles(int capacity) {
        super(capacity);
    }
}
