package com.wildcrowntweaks.mobs;

import com.wildcrowntweaks.Config;
import com.wildcrowntweaks.WildcrownTweaks;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

public final class AnimaliumEvents {
    /** The mobs that the Bandits resource pack turns into bandits. */
    private static final TagKey<EntityType<?>> BANDITS = TagKey.create(Registries.ENTITY_TYPE,
            new ResourceLocation(WildcrownTweaks.MOD_ID, "bandits"));

    /** Pillagers of other mods that are no illagers in the code, such as the soldiers of The Pillager Legion. */
    private static final TagKey<EntityType<?>> PILLAGERS = TagKey.create(Registries.ENTITY_TYPE,
            new ResourceLocation(WildcrownTweaks.MOD_ID, "pillagers"));

    private AnimaliumEvents() {
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof Mob mob) {
            var id = ForgeRegistries.ENTITY_TYPES.getKey(mob.getType());
            if (id != null && id.getNamespace().equals("animalium")) {
                mob.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(mob, Mob.class, 10, true, false,
                        AnimaliumEvents::isPrey));
            }
        }
    }

    /** All soldiers of Valarian Conquest have the same entity type; its bandits are those in the team "Bandits". */
    private static boolean isValarianBandit(LivingEntity other) {
        return other.getTeam() != null && other.getTeam().getName().equals("Bandits");
    }

    private static boolean isDeadlyWildlife(LivingEntity other) {
        var id = ForgeRegistries.ENTITY_TYPES.getKey(other.getType());
        return id != null && id.getNamespace().equals("deadlywildlife");
    }

    private static boolean isPrey(LivingEntity other) {
        return Config.ANIMALIUM_AGAINST_BANDITS.get() && (other.getType().is(BANDITS) || isValarianBandit(other))
                || Config.ANIMALIUM_AGAINST_PILLAGERS.get() && (other instanceof AbstractIllager || other.getType().is(PILLAGERS))
                || Config.ANIMALIUM_AGAINST_VILLAGES.get() && (other instanceof AbstractVillager || other instanceof IronGolem)
                || Config.ANIMALIUM_AGAINST_WILDLIFE.get() && isDeadlyWildlife(other);
    }
}
