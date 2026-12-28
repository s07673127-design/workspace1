package com.civilizations.piglin;

import com.civilizations.BuiltinContent;
import com.civilizations.Civilizations;
import com.civilizations.citizen.Citizen;
import com.civilizations.citizen.Memory;
import com.civilizations.config.CommonConfig;
import com.civilizations.reputation.Reputation;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.UUID;

/** Whom Piglins fight. Works with the anger memory of the vanilla Piglin AI, no behaviour is replaced. */
@Mod.EventBusSubscriber(modid = Civilizations.MOD_ID)
public final class PiglinRelations {
    private static final int ANGER_TICKS = 600;
    private static final double ALLY_RANGE = 16.0;

    private PiglinRelations() {
    }

    public static void anger(Piglin piglin, LivingEntity target) {
        Citizen citizen = Citizen.get(piglin);
        if (citizen == null || !citizen.isCaptive()) {
            Brain<Piglin> brain = piglin.getBrain();
            brain.eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
            brain.setMemoryWithExpiry(MemoryModuleType.ANGRY_AT, target.getUUID(), ANGER_TICKS);
        }
    }

    public static boolean isAngryAt(Piglin piglin, LivingEntity target) {
        return piglin.getBrain().getMemory(MemoryModuleType.ANGRY_AT).filter(target.getUUID()::equals).isPresent();
    }

    public static void calm(Piglin piglin) {
        Brain<Piglin> brain = piglin.getBrain();
        brain.eraseMemory(MemoryModuleType.ANGRY_AT);
        brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
        brain.eraseMemory(MemoryModuleType.WALK_TARGET);
        brain.eraseMemory(MemoryModuleType.AVOID_TARGET);
        piglin.getNavigation().stop();
        piglin.setAggressive(false);
    }

    /** Everybody around who is after this player loses interest. */
    public static void calmNearby(LivingEntity player, double range) {
        for (Piglin piglin : player.level().getEntitiesOfClass(Piglin.class, player.getBoundingBox().inflate(range))) {
            if (isAngryAt(piglin, player) || piglin.getTarget() == player) {
                calm(piglin);
            }
        }
    }

    static List<Piglin> citizensNear(LivingEntity center, double range) {
        return center.level().getEntitiesOfClass(Piglin.class, center.getBoundingBox().inflate(range), piglin -> {
            Citizen citizen = Citizen.active(piglin);
            return piglin != center && piglin.isAlive() && !piglin.isBaby() && citizen != null && !citizen.isCaptive();
        });
    }

    static void celebrate(LivingEntity center) {
        int left = 6;
        for (Piglin piglin : citizensNear(center, ALLY_RANGE)) {
            if (left-- <= 0) {
                break;
            }
            piglin.playSound(SoundEvents.PIGLIN_CELEBRATE, 1.0F, piglin.getVoicePitch());
            ((ServerLevel) piglin.level()).sendParticles(ParticleTypes.HAPPY_VILLAGER, piglin.getX(), piglin.getY(1.0),
                    piglin.getZ(), 4, 0.3, 0.3, 0.3, 0.0);
        }
    }

    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Piglin piglin) || event.getNewTarget() == null) {
            return;
        }
        Citizen citizen = Citizen.active(piglin);
        if (citizen == null) {
            return;
        }
        if (citizen.isCaptive() || !Duels.mayAttack(piglin, event.getNewTarget())) {
            event.setCanceled(true);
        } else if (event.getNewTarget() instanceof ServerPlayer player && !isAngryAt(piglin, player)
                && Reputation.get(player, BuiltinContent.PIGLIN) >= CommonConfig.PEACE_LEVEL.get()) {
            // A friend does not need gold armour. Real anger, for example after a theft, still counts.
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (event.getSource().getEntity() instanceof Piglin hunter && event.getEntity() instanceof Hoglin) {
            Citizen citizen = Citizen.active(hunter);
            if (citizen != null && citizen.is(BuiltinContent.HUNTER)) {
                event.setAmount(event.getAmount() * 1.5F);
            }
        }
        // Warriors who owe a player their life help him once he is an ally.
        if (event.getEntity() instanceof ServerPlayer player && event.getSource().getEntity() instanceof Mob attacker
                && !(attacker instanceof AbstractPiglin) && attacker.level().dimensionType().piglinSafe()
                && BuiltinContent.PIGLIN.enabled().getAsBoolean() && Reputation.level(player, BuiltinContent.PIGLIN) >= 4) {
            for (Piglin piglin : citizensNear(player, ALLY_RANGE)) {
                if (owesLife(piglin, player.getUUID()) && piglin.getTarget() == null) {
                    anger(piglin, attacker);
                }
            }
        }
    }

    private static boolean owesLife(Piglin piglin, UUID player) {
        Citizen citizen = Citizen.get(piglin);
        return citizen != null && (citizen.remembers(player, Memory.RELEASED_WARRIOR)
                || citizen.remembers(player, Memory.FREED_CAPTIVE));
    }
}
