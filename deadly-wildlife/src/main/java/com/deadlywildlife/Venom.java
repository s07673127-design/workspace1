package com.deadlywildlife;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jetbrains.annotations.Nullable;

/** A venom: hurts in steps, slows, weakens or lowers the greatest health. Milk removes it like every effect. */
public final class Venom extends MobEffect {
    /** Ticks between two points of damage for level 1, 2, 3 and 4. */
    @Nullable private final int[] every;

    Venom(int color, @Nullable int[] every, double move, double attackSpeed, double strength, double health) {
        super(MobEffectCategory.HARMFUL, color);
        this.every = every;
        if (move != 0) {
            addAttributeModifier(Attributes.MOVEMENT_SPEED, "5b1f0b2e-5d02-4e0c-9d59-0f6f3d1b7a01", move, AttributeModifier.Operation.MULTIPLY_TOTAL);
        }
        if (attackSpeed != 0) {
            addAttributeModifier(Attributes.ATTACK_SPEED, "5b1f0b2e-5d02-4e0c-9d59-0f6f3d1b7a02", attackSpeed, AttributeModifier.Operation.MULTIPLY_TOTAL);
        }
        if (strength != 0) {
            addAttributeModifier(Attributes.ATTACK_DAMAGE, "5b1f0b2e-5d02-4e0c-9d59-0f6f3d1b7a03", strength, AttributeModifier.Operation.MULTIPLY_TOTAL);
        }
        if (health != 0) {
            addAttributeModifier(Attributes.MAX_HEALTH, "5b1f0b2e-5d02-4e0c-9d59-0f6f3d1b7a04", health, AttributeModifier.Operation.ADDITION);
        }
    }

    @Override
    public boolean isDurationEffectTick(int duration, int level) {
        return every != null && duration % every[Math.min(level, every.length - 1)] == 0;
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int level) {
        if (!entity.level().isClientSide && (Config.VENOM_KILLS.get() || entity.getHealth() > 1)) {
            entity.hurt(DeadlyWildlife.damage(entity.level(), DeadlyWildlife.VENOM_DAMAGE, null), 1);
        }
    }
}
