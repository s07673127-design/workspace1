package com.wildcrowntweaks.mobs;

import com.wildcrowntweaks.Config;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** About half of the animals that were bred carry their young for two days. */
public final class Expecting {
    public static final String DATA = "WildcrownExpecting";

    private Expecting() {
    }

    /** The young that would be there now is kept as it is, so colours and kinds stay right. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreed(BabyEntitySpawnEvent event) {
        AgeableMob child = event.getChild();
        if (child == null || !(event.getParentA() instanceof Animal one) || !(event.getParentB() instanceof Animal other) || one.level().isClientSide
                || one.getRandom().nextDouble() >= Config.ANIMALS_EXPECT.get()) {
            return;
        }
        Animal mother = one.getRandom().nextBoolean() ? one : other;
        CompoundTag young = new CompoundTag();
        if (mother.getPersistentData().contains(DATA) || !child.saveAsPassenger(young)) {
            return;
        }
        CompoundTag data = new CompoundTag();
        data.put("Young", young);
        data.putLong("Until", mother.level().getDayTime() + Config.ANIMALS_EXPECT_DAYS.get() * 24000L);
        mother.getPersistentData().put(DATA, data);
        event.setCanceled(true);
        if (event.getCausedByPlayer() != null) {
            event.getCausedByPlayer().displayClientMessage(net.minecraft.network.chat.Component.translatable("message.wildcrowntweaks.expecting", mother.getDisplayName()), true);
        }
    }

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent event) {
        if (event.getEntity().tickCount % 60 != 0 || !(event.getEntity() instanceof Animal mother) || !(mother.level() instanceof ServerLevel level)
                || !mother.getPersistentData().contains(DATA)) {
            return;
        }
        CompoundTag data = mother.getPersistentData().getCompound(DATA);
        if (level.getDayTime() < data.getLong("Until")) {
            // No second young meanwhile.
            mother.setAge(Math.max(mother.getAge(), 200));
            mother.resetLove();
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, mother.getX(), mother.getY(0.6), mother.getZ(), 1, 0.3, 0.1, 0.3, 0);
            return;
        }
        mother.getPersistentData().remove(DATA);
        EntityType.create(data.getCompound("Young"), level).ifPresent(young -> {
            young.moveTo(mother.getX(), mother.getY(), mother.getZ(), mother.getYRot(), 0);
            if (young instanceof AgeableMob child) {
                child.setBaby(true);
            }
            level.addFreshEntityWithPassengers(young);
            level.sendParticles(ParticleTypes.HEART, mother.getX(), mother.getY(1), mother.getZ(), 6, 0.4, 0.3, 0.4, 0);
        });
    }
}
