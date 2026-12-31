package com.wildcrowntweaks.creeper;

import com.wildcrowntweaks.Config;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

public final class CreeperEvents {
    private static final String NEXT_BABY = "wildcrowntweaks.nextBaby";

    private CreeperEvents() {
    }

    /** Before any other mod reads the list of blocks. Damage and knockback stay. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (Config.CREEPERS_KEEP_BLOCKS.get() && isCreeper(event.getExplosion().getDirectSourceEntity())) {
            event.getAffectedBlocks().clear();
        }
    }

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Creeper creeper && event.getNewTarget() instanceof Player && isPeaceful(creeper.level())) {
            event.setCanceled(true);
        }
    }

    /** In the morning creepers let go of the player they were after. */
    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent event) {
        if (event.getEntity() instanceof Creeper creeper && !creeper.level().isClientSide && creeper.getTarget() instanceof Player
                && isPeaceful(creeper.level())) {
            creeper.setTarget(null);
            creeper.setSwellDir(-1);
        }
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof Creeper creeper && !(creeper instanceof BabyCreeper)) {
            // Ahead of strolling, behind fleeing from cats.
            creeper.goalSelector.addGoal(4, new CourtshipGoal(creeper));
        }
    }

    /** Creepers of other mods need not extend the normal one. */
    private static boolean isCreeper(Entity entity) {
        if (entity == null || entity instanceof Creeper) {
            return entity != null;
        }
        var id = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        return id != null && id.getPath().contains("creeper");
    }

    private static boolean isPeaceful(Level level) {
        return Config.CREEPERS_PEACEFUL_BY_DAY.get() && isDay(level);
    }

    /** By the clock, so that a thunderstorm or a cave does not turn day into night. The Nether and the End have no day. */
    static boolean isDay(Level level) {
        return !level.dimensionType().hasFixedTime() && level.getDayTime() % 24000L < 13000L;
    }

    static void pause(Creeper creeper) {
        creeper.getPersistentData().putLong(NEXT_BABY, creeper.level().getGameTime() + Config.CREEPER_FAMILY_PAUSE.get() * 20L);
    }

    static boolean isReady(Creeper creeper) {
        return creeper.isAlive() && creeper.getTarget() == null && !creeper.isIgnited()
                && creeper.level().getGameTime() >= creeper.getPersistentData().getLong(NEXT_BABY);
    }
}
