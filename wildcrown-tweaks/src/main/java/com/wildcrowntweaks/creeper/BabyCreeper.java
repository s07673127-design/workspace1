package com.wildcrowntweaks.creeper;

import com.wildcrowntweaks.Config;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Attacks nobody, never explodes and dies after two seconds, or grows up if the settings say so. */
public final class BabyCreeper extends Creeper {
    private int age;

    public BabyCreeper(EntityType<? extends BabyCreeper> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Ocelot.class, 6.0F, 1.0D, 1.2D));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Cat.class, 6.0F, 1.0D, 1.2D));
        goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.9D));
        goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
    }

    @Override
    public void setTarget(LivingEntity target) {
        super.setTarget(null);
    }

    /** Flint and steel would light an ordinary creeper. */
    @Override
    public void ignite() {
    }

    @Override
    public boolean isIgnited() {
        return false;
    }

    @Override
    public void setSwellDir(int direction) {
        super.setSwellDir(-1);
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() + 0.5F;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel) || !isAlive()) {
            return;
        }
        age++;
        int lives = Config.BABY_LIVES.get() * 20;
        if (lives > 0) {
            if (age >= lives) {
                kill();
            }
        } else if (age >= Config.BABY_GROWS_UP.get() * 20) {
            Creeper grown = convertTo(EntityType.CREEPER, false);
            if (grown != null) {
                CreeperEvents.pause(grown);
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("BabyAge", age);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        age = tag.getInt("BabyAge");
    }
}
