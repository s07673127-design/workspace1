package com.wildcrowntweaks.mobs;

import com.wildcrowntweaks.Config;
import com.wildcrowntweaks.WildcrownTweaks;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

public final class AnimaliumEvents {
    /** The mobs that the Bandits resource pack turns into bandits. */
    private static final TagKey<EntityType<?>> BANDITS = TagKey.create(Registries.ENTITY_TYPE,
            new ResourceLocation(WildcrownTweaks.MOD_ID, "bandits"));

    private AnimaliumEvents() {
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof Mob mob && Config.ANIMALIUM_AGAINST_BANDITS.get()) {
            var id = ForgeRegistries.ENTITY_TYPES.getKey(mob.getType());
            if (id != null && id.getNamespace().equals("animalium")) {
                mob.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(mob, Mob.class, 10, true, false,
                        other -> other.getType().is(BANDITS)));
            }
        }
    }
}
