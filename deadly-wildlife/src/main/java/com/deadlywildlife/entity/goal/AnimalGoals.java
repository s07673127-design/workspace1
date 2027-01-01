package com.deadlywildlife.entity.goal;

import com.deadlywildlife.DeadlyWildlife;
import com.deadlywildlife.Species;
import com.deadlywildlife.entity.DeadlyAnimal;
import java.util.function.Predicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;

/** Puts the behaviour of a species together. */
public final class AnimalGoals {
    private AnimalGoals() {
    }

    public static void register(DeadlyAnimal animal, GoalSelector goals, GoalSelector targets) {
        Species species = animal.species();
        if (species.move.equals("drift")) {
            return;
        }
        boolean floats = !species.swims() && !species.flies() && !species.move.equals("amphibious");
        if (floats) {
            goals.addGoal(0, new FloatGoal(animal));
        }
        goals.addGoal(1, new AvoidEntityGoal<>(animal, Player.class, 14, 1.4, 1.7, player -> animal.isFleeing()));
        if (species.is("shy")) {
            goals.addGoal(1, new AvoidEntityGoal<>(animal, Player.class, (float) species.radius, 1.1, 1.4, player -> animal.getTarget() == null));
        }
        if (species.is("territorial") || species.is("calm") && species.warning > 0) {
            goals.addGoal(2, new ThreatenGoal(animal));
        }
        if (species.has("swoops")) {
            goals.addGoal(3, new RetreatGoal(animal));
        }
        if (species.has("circles")) {
            goals.addGoal(3, new CircleGoal(animal));
        }
        if (species.has("charges")) {
            goals.addGoal(3, new ChargeGoal(animal));
        }
        if (species.has("leaps")) {
            goals.addGoal(3, new LeapAtTargetGoal(animal, .45F));
        }
        if (species.has("stalks")) {
            goals.addGoal(4, new StalkGoal(animal));
        }
        if (species.damage > 0) {
            goals.addGoal(5, new StrikeGoal(animal));
        }
        if (species.has("hides") || species.is("ambush")) {
            goals.addGoal(6, new HideGoal(animal));
        }
        if (species.swims()) {
            goals.addGoal(7, new RandomSwimmingGoal(animal, 1, species.has("benthic") ? 120 : 15));
        } else if (species.flies()) {
            goals.addGoal(7, new WaterAvoidingRandomFlyingGoal(animal, 1));
        } else if (species.move.equals("amphibious")) {
            goals.addGoal(7, new RandomStrollGoal(animal, .8, 80));
        } else {
            goals.addGoal(7, new WaterAvoidingRandomStrollGoal(animal, .8));
        }
        goals.addGoal(8, new LookAtPlayerGoal(animal, Player.class, 8));
        goals.addGoal(9, new RandomLookAroundGoal(animal));

        if (species.damage <= 0) {
            return;
        }
        HurtByTargetGoal revenge = new HurtByTargetGoal(animal);
        if (species.has("pack") || species.has("herd")) {
            revenge.setAlertOthers();
        }
        targets.addGoal(1, revenge);
        if (species.is("hunter") || species.is("ambush")) {
            targets.addGoal(2, new NearestAttackableTargetGoal<>(animal, Player.class, 10, true, false,
                    player -> !animal.isFleeing() && animal.isActive() && player.distanceToSqr(animal) < species.radius * species.radius));
        }
        // Not the insects and other tiny ones: an iron golem would only step on them.
        if (species.health >= 10 && (species.is("hunter") || species.is("ambush") || species.is("territorial"))) {
            double reach = Math.max(12, Math.min(species.radius, 24));
            targets.addGoal(3, new NearestAttackableTargetGoal<>(animal, LivingEntity.class, 20, true, false,
                    other -> !animal.isFleeing() && animal.isActive() && Factions.contains(other) && other.distanceToSqr(animal) < reach * reach
                            && (species.swims() ? other.isInWater() : !other.isEyeInFluid(FluidTags.WATER))));
        }
        if (species.has("blood")) {
            // A wounded swimmer is noticed from far away.
            targets.addGoal(2, new NearestAttackableTargetGoal<>(animal, LivingEntity.class, 20, false, false,
                    other -> other.isInWater() && other.getHealth() < other.getMaxHealth() * .9F && !(other instanceof DeadlyAnimal)));
        }
        hunts(animal, targets, "hunts", "prey");
        hunts(animal, targets, "hunts_small", "small_prey");
        hunts(animal, targets, "hunts_sea", "sea_prey");
        hunts(animal, targets, "hunts_snakes", "snakes");
    }

    private static void hunts(DeadlyAnimal animal, GoalSelector targets, String trait, String tag) {
        if (animal.species().has(trait)) {
            TagKey<EntityType<?>> prey = TagKey.create(Registries.ENTITY_TYPE, DeadlyWildlife.id(tag));
            Predicate<LivingEntity> eats = other -> animal.isHungry() && other.getType().is(prey) && !other.hasCustomName()
                    && !(other instanceof TamableAnimal pet && pet.isTame()) && (animal.species().swims() || !other.isEyeInFluid(FluidTags.WATER));
            targets.addGoal(4, new NearestAttackableTargetGoal<>(animal, LivingEntity.class, 80, true, false, eats));
        }
    }
}
