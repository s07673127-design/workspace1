package com.wildcrowntweaks.mobs;

import com.wildcrowntweaks.Config;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraftforge.event.entity.EntityMobGriefingEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/** Endermen leave the world as it is, and the animals of Deadly Wildlife are a rare sight. */
public final class QuietEvents {
    private static final String DEADLY = "deadlywildlife";

    private QuietEvents() {
    }

    /** Endermen ask this before they take or place a block. */
    @SubscribeEvent
    public static void onGriefing(EntityMobGriefingEvent event) {
        if (event.getEntity() instanceof EnderMan && Config.ENDERMEN_KEEP_BLOCKS.get()) {
            event.setResult(Event.Result.DENY);
        }
    }

    /** Eggs, commands and spawners are not touched. Chance alone would only fill the world more slowly, so there is a limit too. */
    @SubscribeEvent
    public static void onAppear(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL && event.getSpawnType() != MobSpawnType.CHUNK_GENERATION || !isDeadly(event.getEntity())) {
            return;
        }
        boolean bull = ForgeRegistries.ENTITY_TYPES.getKey(event.getEntity().getType()).getPath().equals("cape_buffalo");
        double chance = bull ? Config.BULL_CHANCE.get() : Config.DEADLY_CHANCE.get();
        int most = bull ? Math.max(1, Config.DEADLY_NEARBY.get() / 2) : Config.DEADLY_NEARBY.get();
        if (event.getLevel().getRandom().nextDouble() >= chance || event.getLevel().getEntitiesOfClass(Mob.class,
                event.getEntity().getBoundingBox().inflate(96), QuietEvents::isDeadly).size() >= most) {
            event.setResult(Event.Result.DENY);
        }
    }

    private static boolean isDeadly(Entity entity) {
        var id = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        return id != null && id.getNamespace().equals(DEADLY);
    }
}
