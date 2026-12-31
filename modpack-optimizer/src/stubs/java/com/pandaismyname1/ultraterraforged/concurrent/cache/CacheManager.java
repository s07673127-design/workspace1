package com.pandaismyname1.ultraterraforged.concurrent.cache;

import com.pandaismyname1.ultraterraforged.concurrent.cache.map.LongMap;

import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;

public class CacheManager {
    public static Cache createCache(int capacity, long expireTime, long pollInterval, TimeUnit unit, IntFunction<LongMap> map) {
        throw new AssertionError();
    }
}
