package com.modpackoptimizer.fix;

import net.minecraft.world.level.biome.Climate;

/** What one thread was told last about the biome of a place. */
public final class LastBiome {
    private static final ThreadLocal<LastBiome> LAST = ThreadLocal.withInitial(LastBiome::new);
    private Object list;
    private Climate.TargetPoint point;
    private int x;
    private int y;
    private int z;
    private Object biome;

    public static LastBiome get() {
        return LAST.get();
    }

    public Object known(Object list, Climate.TargetPoint point, int x, int y, int z) {
        return this.list == list && this.x == x && this.z == z && this.y == y && point.equals(this.point) ? biome : null;
    }

    public void keep(Object list, Climate.TargetPoint point, int x, int y, int z, Object biome) {
        this.list = list;
        this.point = point;
        this.x = x;
        this.y = y;
        this.z = z;
        this.biome = biome;
    }

    private LastBiome() {}
}
