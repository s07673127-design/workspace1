package com.livingvillages.work.jobs;

import com.livingvillages.config.VillageConfig;
import com.livingvillages.village.Village;
import com.livingvillages.work.Job;
import com.livingvillages.work.Pose;
import com.livingvillages.work.Role;
import java.util.Comparator;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;

/** Brings a healing potion to somebody who is hurt. */
public final class HealingJob extends Job {
    private static final String KEY = "Heal";
    private static final String TREATED = "LivingVillagesTreatedUntil";
    private static final int TREATMENT_TICKS = 40;
    private static final int PATIENT_PAUSE = 600;

    private final LivingEntity patient;
    private int treatment;

    public HealingJob(Village village, Villager worker, LivingEntity patient) {
        super(Role.HEALER, village, worker);
        this.patient = patient;
    }

    public static int treatmentsLeft(Villager villager, ServerLevel level) {
        return VillageConfig.HEALS_PER_DAY.get() - DailyLimit.used(villager, level, KEY);
    }

    @Nullable
    public static LivingEntity findPatient(Villager healer, Village village, ServerLevel level) {
        double range = VillageConfig.HEAL_RANGE.get();
        return level.getEntitiesOfClass(LivingEntity.class, healer.getBoundingBox().inflate(range, 8.0, range),
                        e -> e != healer && needsHelp(healer, e) && !isTaken(village, e)).stream()
                .min(Comparator.comparingDouble(e -> e.getHealth() / e.getMaxHealth())).orElse(null);
    }

    private static boolean isTaken(Village village, LivingEntity patient) {
        return village.jobs().values().stream().anyMatch(j -> j instanceof HealingJob h && h.patient == patient);
    }

    private static boolean needsHelp(Villager healer, LivingEntity e) {
        if (!e.isAlive() || e.getHealth() > e.getMaxHealth() * 0.7F
                || e.getPersistentData().getLong(TREATED) > e.level().getGameTime()) {
            return false;
        }
        if (e instanceof Player p) {
            // Nobody treats a player who harms the village.
            return VillageConfig.HEAL_PLAYERS.get() && !p.isSpectator() && !p.isCreative() && healer.getPlayerReputation(p) >= -15;
        }
        return e instanceof Villager && VillageConfig.HEAL_VILLAGERS.get();
    }

    @Override
    protected void start() {
        hold(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.HEALING));
    }

    @Override
    protected int maxAge() {
        return 600;
    }

    @Override
    protected boolean tick() {
        if (!patient.isAlive() || patient.isRemoved() || patient.level() != level || patient.getHealth() >= patient.getMaxHealth()) {
            return false;
        }
        if (treatment == 0 || worker.distanceToSqr(patient) > 16.0) {
            treatment = 0;
            Walk walk = walkTo(patient.blockPosition(), 2.2, 2.0, 0.65F);
            if (walk != Walk.ARRIVED) {
                setPose(Pose.NONE, null);
                return walk != Walk.FAILED;
            }
        }
        standAt(patient);
        if (treatment == 0) {
            setPose(Pose.HEAL, null);
            level.playSound(null, worker, SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 0.8F, 1.2F);
        }
        treatment++;
        if (treatment % 5 == 0) {
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, patient.getX(), patient.getY() + patient.getBbHeight() * 0.6, patient.getZ(),
                    3, 0.35, 0.45, 0.35, 0.0);
        }
        if (treatment % 20 == 0) {
            swing();
        }
        if (treatment < TREATMENT_TICKS) {
            return true;
        }
        patient.heal(6.0F);
        patient.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0), worker);
        CompoundTag data = patient.getPersistentData();
        data.putLong(TREATED, level.getGameTime() + PATIENT_PAUSE);
        DailyLimit.use(worker, level, KEY);
        level.playSound(null, patient, SoundEvents.GENERIC_DRINK, SoundSource.NEUTRAL, 0.8F, 1.0F);
        level.sendParticles(ParticleTypes.HEART, patient.getX(), patient.getY() + patient.getBbHeight() + 0.2, patient.getZ(),
                5, 0.4, 0.2, 0.4, 0.0);
        return false;
    }
}
