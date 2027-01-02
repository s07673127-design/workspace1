package com.mcatogether.client;

import com.mcatogether.Bandit;
import forge.net.conczin.mca.entity.ZombieVillagerEntityMCA;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/** Which of the pictures of the mod Bandits a zombie villager wears: always the same one, chosen by their id. */
public final class BanditLooks {
    private static final int COUNT = 28;
    private static final ResourceLocation[] ALL = new ResourceLocation[COUNT];

    static {
        ALL[0] = new ResourceLocation("textures/entity/zombie/zombie.png");
        for (int i = 1; i < COUNT; i++) {
            ALL[i] = new ResourceLocation("optifine/random/entity/zombie/zombie" + (i + 1) + ".png");
        }
    }

    private BanditLooks() {
    }

    /** Null for everybody else, and without the mod Bandits. */
    @Nullable
    public static ResourceLocation of(LivingEntity who) {
        if (!(who instanceof ZombieVillagerEntityMCA) || !Bandit.THERE) {
            return null;
        }
        ResourceLocation look = ALL[Math.floorMod(who.getUUID().hashCode() * 31, COUNT)];
        return Minecraft.getInstance().getResourceManager().getResource(look).isPresent() ? look : ALL[0];
    }
}
