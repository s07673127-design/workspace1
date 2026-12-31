package com.wildcrowntweaks.mobs;

import com.wildcrowntweaks.Config;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * In the End only Endermen and the dragon appear. What a player brings along, calls or builds is let in, and nothing that
 * already lives there is taken away.
 */
public final class EndEvents {
    private static final String BROUGHT = "wildcrowntweaks.brought";

    private static final Set<MobSpawnType> BY_PLAYERS = EnumSet.of(MobSpawnType.SPAWN_EGG, MobSpawnType.COMMAND, MobSpawnType.DISPENSER,
            MobSpawnType.BUCKET, MobSpawnType.BREEDING);

    private EndEvents() {
    }

    /** Spares the game the search for places for mobs that would be turned away. */
    @SubscribeEvent
    public static void onPotentialSpawns(LevelEvent.PotentialSpawns event) {
        if (isGuarded(event.getLevel())) {
            List.copyOf(event.getSpawnerDataList()).stream().filter(data -> !isAllowed(data.type)).forEach(event::removeSpawnerData);
        }
    }

    /** The mark travels along with the other data of the entity. */
    @SubscribeEvent
    public static void onTravel(EntityTravelToDimensionEvent event) {
        if (event.getDimension() == Level.END && event.getEntity() instanceof Mob mob) {
            mob.getPersistentData().putBoolean(BROUGHT, true);
        }
    }

    /** Also the inhabitants of new End cities come through here, and mobs that other mods put into the world themselves. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() && isGuarded(event.getLevel()) && event.getEntity() instanceof Mob mob
                && !isAllowed(mob.getType()) && !isBrought(mob)) {
            event.setCanceled(true);
        }
    }

    private static boolean isBrought(Mob mob) {
        return mob.getPersistentData().getBoolean(BROUGHT) || mob.getSpawnType() != null && BY_PLAYERS.contains(mob.getSpawnType())
                || mob instanceof OwnableEntity ownable && ownable.getOwnerUUID() != null;
    }

    private static boolean isGuarded(LevelAccessor level) {
        return level instanceof Level real && !real.isClientSide && real.dimension() == Level.END && Config.END_ONLY_ENDERMEN.get();
    }

    private static boolean isAllowed(EntityType<?> type) {
        var id = ForgeRegistries.ENTITY_TYPES.getKey(type);
        return id != null && Config.END_ALLOWED.get().contains(id.toString());
    }
}
