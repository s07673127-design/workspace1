package com.deadlywildlife.entity.goal;

import com.deadlywildlife.DeadlyWildlife;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Set;

/** Peoples of the game and of other mods: for a beast of prey they are all the same. */
public final class Factions {
    /** For whoever wants to add more with a data pack. */
    private static final TagKey<EntityType<?>> MORE = TagKey.create(Registries.ENTITY_TYPE, DeadlyWildlife.id("factions"));
    /** Mods whose walking creatures are all soldiers or citizens of some people. */
    private static final Set<String> MODS = Set.of("hundred_years_war", "valarian_conquest", "the_pillager_legion_", "dwarfs_tyranny",
            "wildcrownpeoples", "guardvillagers", "guardribbits", "ribbits", "recruits", "samurai_dynasty");

    private Factions() {
    }

    public static boolean contains(LivingEntity other) {
        if (other instanceof AbstractVillager || other instanceof AbstractIllager || other instanceof AbstractPiglin
                || other instanceof IronGolem || other.getType().is(MORE)) {
            return true;
        }
        if (!(other instanceof PathfinderMob) || other instanceof Animal) {
            return false;
        }
        var id = ForgeRegistries.ENTITY_TYPES.getKey(other.getType());
        return id != null && MODS.contains(id.getNamespace());
    }
}
