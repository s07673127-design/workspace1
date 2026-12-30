package com.livingvillages.village;

import com.livingvillages.LivingVillages;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

public final class ModTags {
    /** Plants a gardener mows. */
    public static final TagKey<Block> WEEDS = tag("weeds");
    /** Surfaces that count as village road. */
    public static final TagKey<Block> ROADS = tag("roads");
    /** Natural ground: holes in it are filled for free and the wall may stand on it. */
    public static final TagKey<Block> GROUND = tag("natural_ground");
    /** Blocks that are never restored after an explosion, so nothing valuable can be duplicated. */
    public static final TagKey<Block> NEVER_RESTORED = tag("never_restored");

    private ModTags() {
    }

    private static TagKey<Block> tag(String name) {
        return TagKey.create(Registries.BLOCK, LivingVillages.id(name));
    }
}
