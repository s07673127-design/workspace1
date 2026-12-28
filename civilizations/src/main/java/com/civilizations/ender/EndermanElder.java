package com.civilizations.ender;

import com.civilizations.BuiltinContent;
import com.civilizations.config.CommonConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** A rare, old and wise Enderman of the outer End. Gives quests and does not carry blocks around. */
public class EndermanElder extends EnderMan {
    public static final float SCALE = 1.2F;
    private static final int BLOCK_GOAL_PRIORITY = 10;

    public EndermanElder(EntityType<? extends EndermanElder> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return EnderMan.createAttributes().add(Attributes.MAX_HEALTH, 80.0).add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.ARMOR, 6.0).add(Attributes.MOVEMENT_SPEED, 0.26);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // Vanilla only uses these priorities for picking up and placing blocks.
        List.copyOf(goalSelector.getAvailableGoals()).stream().filter(goal -> goal.getPriority() >= BLOCK_GOAL_PRIORITY)
                .map(WrappedGoal::getGoal).forEach(goalSelector::removeGoal);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
        return super.getStandingEyeHeight(pose, dimensions) * SCALE;
    }

    /** Rarity beyond the spawn weight, and never two of them in the same area. */
    public static boolean canSpawn(EntityType<EndermanElder> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos,
                                   RandomSource random) {
        if (!Monster.checkMonsterSpawnRules(type, level, reason, pos, random)) {
            return false;
        }
        if (reason != MobSpawnType.NATURAL && reason != MobSpawnType.CHUNK_GENERATION) {
            return true;
        }
        return BuiltinContent.ENDERMAN.enabled().getAsBoolean() && CommonConfig.isEnabled(BuiltinContent.ENDER_ELDER)
                && random.nextDouble() < CommonConfig.ENDER_ELDER_CHANCE.get()
                && level.getEntitiesOfClass(EndermanElder.class, new AABB(pos).inflate(CommonConfig.ENDER_ELDER_SPACING.get())).isEmpty();
    }
}
