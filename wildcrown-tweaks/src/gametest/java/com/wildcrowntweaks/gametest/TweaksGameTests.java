package com.wildcrowntweaks.gametest;

import com.wildcrowntweaks.Config;
import com.wildcrowntweaks.WildcrownTweaks;
import com.wildcrowntweaks.creeper.BabyCreeper;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder(WildcrownTweaks.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TweaksGameTests {
    private static final BlockPos SPOT = new BlockPos(2, 2, 2);

    private static void room(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 4, 4, 4)) {
            boolean edge = pos.getX() == 0 || pos.getX() == 4 || pos.getZ() == 0 || pos.getZ() == 4;
            helper.setBlock(pos, pos.getY() == 1 ? Blocks.DIRT : edge ? Blocks.GLASS : Blocks.AIR);
        }
    }

    @GameTest(template = "empty", batch = "a_blast", timeoutTicks = 100)
    public static void explosionHurtsButKeepsBlocks(GameTestHelper helper) {
        room(helper);
        helper.setDayTime(18000);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(1, 2, 1));
        Creeper creeper = helper.spawnWithNoFreeWill(EntityType.CREEPER, SPOT);
        float health = cow.getHealth();
        creeper.ignite();
        creeper.setNoAi(false);
        helper.succeedWhen(() -> {
            helper.assertTrue(creeper.isRemoved(), "creeper has not exploded");
            helper.assertTrue(cow.getHealth() < health, "explosion did no damage");
            helper.assertBlockPresent(Blocks.DIRT, new BlockPos(2, 1, 2));
            helper.assertBlockPresent(Blocks.GLASS, new BlockPos(0, 2, 2));
        });
    }

    @GameTest(template = "empty", batch = "a_blast2", timeoutTicks = 100)
    public static void otherExplosionsStillBreakBlocks(GameTestHelper helper) {
        room(helper);
        var pos = helper.absolutePos(SPOT);
        helper.getLevel().explode(null, pos.getX(), pos.getY(), pos.getZ(), 2.0F, Level.ExplosionInteraction.TNT);
        helper.succeedWhen(() -> helper.assertBlockPresent(Blocks.AIR, new BlockPos(2, 1, 2)));
    }

    @GameTest(template = "empty", batch = "b_target", timeoutTicks = 60)
    public static void playersAreSafeByDayOnly(GameTestHelper helper) {
        room(helper);
        Creeper creeper = helper.spawn(EntityType.CREEPER, SPOT);
        var player = helper.makeMockPlayer();
        helper.setDayTime(18000);
        creeper.setTarget(player);
        helper.assertTrue(creeper.getTarget() == player, "no target at night");
        helper.setDayTime(1000);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(creeper.getTarget() == null, "still after the player in the morning");
            creeper.setTarget(player);
            helper.assertTrue(creeper.getTarget() == null, "attacks by day");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "c_family", timeoutTicks = 1200)
    public static void twoCreepersGetOneBaby(GameTestHelper helper) {
        room(helper);
        helper.setDayTime(1000);
        helper.spawn(EntityType.CREEPER, new BlockPos(1, 2, 1));
        helper.spawn(EntityType.CREEPER, new BlockPos(3, 2, 3));
        helper.succeedWhen(() -> {
            helper.assertEntityPresent(WildcrownTweaks.BABY_CREEPER.get());
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(BabyCreeper.class,
                    new net.minecraft.world.phys.AABB(helper.absolutePos(SPOT)).inflate(6)).size() == 1, "more than one baby");
        });
    }

    @GameTest(template = "empty", batch = "d_night", timeoutTicks = 500)
    public static void noBabyAtNight(GameTestHelper helper) {
        room(helper);
        helper.setDayTime(14000);
        helper.spawn(EntityType.CREEPER, new BlockPos(1, 2, 1));
        helper.spawn(EntityType.CREEPER, new BlockPos(3, 2, 3));
        helper.runAfterDelay(450, () -> {
            helper.assertEntityNotPresent(WildcrownTweaks.BABY_CREEPER.get());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "e_grow", timeoutTicks = 300)
    public static void babyIsHarmlessAndGrowsUp(GameTestHelper helper) {
        room(helper);
        helper.setDayTime(1000);
        BabyCreeper baby = helper.spawn(WildcrownTweaks.BABY_CREEPER.get(), SPOT);
        baby.ignite();
        var tag = new net.minecraft.nbt.CompoundTag();
        baby.addAdditionalSaveData(tag);
        tag.putInt("BabyAge", Config.BABY_GROWS_UP.get() * 20 - 100);
        baby.readAdditionalSaveData(tag);
        helper.runAfterDelay(80, () -> helper.assertTrue(baby.isAlive(), "the baby exploded"));
        helper.runAfterDelay(120, () -> helper.succeedWhen(() -> {
            helper.assertEntityPresent(EntityType.CREEPER);
            helper.assertEntityNotPresent(WildcrownTweaks.BABY_CREEPER.get());
        }));
    }

    @GameTest(template = "empty", batch = "f_bear", timeoutTicks = 300)
    public static void bearHuntsZombie(GameTestHelper helper) {
        hunts(helper, "bear", EntityType.ZOMBIE);
    }

    @GameTest(template = "empty", batch = "g_tamed", timeoutTicks = 300)
    public static void tamedBearHuntsStray(GameTestHelper helper) {
        hunts(helper, "bear_tamed", EntityType.STRAY);
    }

    @GameTest(template = "empty", batch = "h_dog", timeoutTicks = 300)
    public static void wildDogHuntsSkeleton(GameTestHelper helper) {
        hunts(helper, "wild_dog", EntityType.SKELETON);
    }

    @GameTest(template = "empty", batch = "i_rat", timeoutTicks = 300)
    public static void ratHuntsHusk(GameTestHelper helper) {
        hunts(helper, "rat", EntityType.HUSK);
    }

    @GameTest(template = "empty", batch = "j_piranha", timeoutTicks = 300)
    public static void piranhaHuntsDrowned(GameTestHelper helper) {
        hunts(helper, "piranha", EntityType.DROWNED);
    }

    private static void hunts(GameTestHelper helper, String animal, EntityType<? extends Mob> bandit) {
        if (!ModList.get().isLoaded("animalium")) {
            helper.succeed();
            return;
        }
        room(helper);
        helper.setDayTime(18000);
        if (animal.equals("piranha")) {
            for (BlockPos pos : BlockPos.betweenClosed(1, 2, 1, 3, 3, 3)) {
                helper.setBlock(pos, Blocks.WATER);
            }
        }
        var id = new ResourceLocation("animalium", animal);
        helper.assertTrue(ForgeRegistries.ENTITY_TYPES.containsKey(id), id + " does not exist");
        // Does not fight back, so that only the animal can have started it.
        Mob victim = helper.spawnWithNoFreeWill(bandit, new BlockPos(1, 2, 1));
        Mob hunter = (Mob) helper.spawn(ForgeRegistries.ENTITY_TYPES.getValue(id), animal.startsWith("bear") ? SPOT : new BlockPos(3, 2, 3));
        helper.succeedWhen(() -> {
            helper.assertTrue(victim.getLastHurtByMob() == hunter || victim.isDeadOrDying(), animal + " has not bitten, target " + hunter.getTarget());
        });
    }
}
