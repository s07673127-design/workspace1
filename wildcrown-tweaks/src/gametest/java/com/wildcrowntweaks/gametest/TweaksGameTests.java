package com.wildcrowntweaks.gametest;

import com.wildcrowntweaks.Config;
import com.wildcrowntweaks.WildcrownTweaks;
import com.wildcrowntweaks.creeper.BabyCreeper;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.PortalInfo;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ITeleporter;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.function.Function;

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

    @GameTest(template = "empty", batch = "a_enderman", timeoutTicks = 100)
    public static void endermenKeepBlocks(GameTestHelper helper) {
        room(helper);
        Entity enderman = helper.spawnWithNoFreeWill(EntityType.ENDERMAN, SPOT);
        Entity zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, SPOT);
        helper.assertTrue(!net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(helper.getLevel(), enderman), "endermen may still take blocks");
        helper.assertTrue(net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(helper.getLevel(), zombie), "others are not meant");
        enderman.discard();
        zombie.discard();
        helper.succeed();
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
    public static void babiesCanBeSwitchedOff(GameTestHelper helper) {
        Config.CREEPER_BABIES.set(false);
        courtship(helper, 0);
    }

    @GameTest(template = "empty", batch = "c_family2", timeoutTicks = 1200)
    public static void twoCreepersGetOneBaby(GameTestHelper helper) {
        courtship(helper, 1);
    }

    private static void courtship(GameTestHelper helper, int babies) {
        room(helper);
        helper.setDayTime(1000);
        // Those of the other tests would count as neighbours.
        helper.getLevel().getEntitiesOfClass(Creeper.class, new AABB(helper.absolutePos(SPOT)).inflate(64)).forEach(Creeper::discard);
        Creeper one = helper.spawn(EntityType.CREEPER, new BlockPos(1, 2, 1));
        Creeper two = helper.spawn(EntityType.CREEPER, new BlockPos(3, 2, 3));
        helper.succeedWhen(() -> {
            helper.assertTrue(one.getPersistentData().contains("wildcrowntweaks.nextBaby")
                    && two.getPersistentData().contains("wildcrowntweaks.nextBaby"), "not finished");
            Config.CREEPER_BABIES.set(true);
            int found = helper.getLevel().getEntitiesOfClass(BabyCreeper.class, new AABB(helper.absolutePos(SPOT)).inflate(6)).size();
            helper.assertTrue(found == babies, "babies: " + found);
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

    @GameTest(template = "empty", batch = "e_dies", timeoutTicks = 100)
    public static void babyDiesAfterTwoSeconds(GameTestHelper helper) {
        room(helper);
        BabyCreeper baby = helper.spawn(WildcrownTweaks.BABY_CREEPER.get(), SPOT);
        helper.runAfterDelay(35, () -> helper.assertTrue(baby.isAlive(), "died too early"));
        helper.runAfterDelay(45, () -> helper.assertTrue(!baby.isAlive(), "still alive"));
        helper.runAfterDelay(70, () -> {
            helper.assertTrue(baby.isRemoved(), "still there");
            helper.assertBlockPresent(Blocks.DIRT, new BlockPos(2, 1, 2));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "e_grow", timeoutTicks = 300)
    public static void babyIsHarmlessAndGrowsUp(GameTestHelper helper) {
        room(helper);
        helper.setDayTime(1000);
        Config.BABY_LIVES.set(0);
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
            Config.BABY_LIVES.set(2);
        }));
    }

    @GameTest(template = "empty", batch = "k_end", timeoutTicks = 400)
    public static void onlyEndermenAppearInTheEnd(GameTestHelper helper) {
        ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        BlockPos pos = new BlockPos(640, 100, 640);
        end.setChunkForced(40, 40, true);
        nether.setChunkForced(40, 40, true);
        helper.runAfterDelay(40, () -> check(helper, end, nether, pos));
    }

    private static void check(GameTestHelper helper, ServerLevel end, ServerLevel nether, BlockPos pos) {
        for (var type : List.of(EntityType.ENDERMAN, EntityType.ENDER_DRAGON)) {
            helper.assertTrue(end.addFreshEntity(at(type.create(end))), type + " turned away");
        }
        for (var type : List.of(EntityType.SHULKER, EntityType.ZOMBIE, EntityType.COW, EntityType.PHANTOM)) {
            helper.assertTrue(!end.addFreshEntity(at(type.create(end))), type + " let in");
            helper.assertTrue(helper.getLevel().addFreshEntity(at(type.create(helper.getLevel()))), type + " turned away from the Overworld");
        }
        Zombie called = EntityType.ZOMBIE.spawn(end, pos, MobSpawnType.SPAWN_EGG);
        helper.assertTrue(called != null && end.getEntity(called.getUUID()) == called, "spawn egg");
        // A shulker of a new End city: added when its chunk is finished.
        Shulker shulker = EntityType.SHULKER.create(end);
        end.addWorldGenChunkEntities(java.util.stream.Stream.of(at(shulker)));
        helper.assertTrue(end.getEntity(shulker.getUUID()) == null, "shulker of a city");
        Shulker old = EntityType.SHULKER.create(end);
        end.addLegacyChunkEntities(java.util.stream.Stream.of(at(old)));
        helper.assertTrue(end.getEntity(old.getUUID()) == old, "old shulker gone");
        // Travels as through a portal, without one.
        Cow cow = EntityType.COW.create(nether);
        nether.addFreshEntity(at(cow));
        var arrived = cow.changeDimension(end, new ITeleporter() {
            @Override
            public PortalInfo getPortalInfo(Entity entity, ServerLevel to, Function<ServerLevel, PortalInfo> usual) {
                return new PortalInfo(entity.position(), entity.getDeltaMovement(), 0.0F, 0.0F);
            }
        });
        helper.assertTrue(arrived != null && end.getEntity(arrived.getUUID()) == arrived, "cow from the Nether");
        var spawns = new LevelEvent.PotentialSpawns(end, MobCategory.MONSTER, pos, WeightedRandomList.create(
                new MobSpawnSettings.SpawnerData(EntityType.ENDERMAN, 1, 1, 1), new MobSpawnSettings.SpawnerData(EntityType.HUSK, 1, 1, 1)));
        MinecraftForge.EVENT_BUS.post(spawns);
        helper.assertTrue(spawns.getSpawnerDataList().size() == 1 && spawns.getSpawnerDataList().get(0).type == EntityType.ENDERMAN, "list");
        helper.succeed();
    }

    private static <T extends Entity> T at(T entity) {
        entity.moveTo(640.5, 100.0, 640.5);
        return entity;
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

    @GameTest(template = "empty", batch = "k_bear_pillager", timeoutTicks = 300)
    public static void bearHuntsPillager(GameTestHelper helper) {
        hunts(helper, "bear", EntityType.PILLAGER);
    }

    @GameTest(template = "empty", batch = "l_dog_vindicator", timeoutTicks = 300)
    public static void wildDogHuntsVindicator(GameTestHelper helper) {
        hunts(helper, "wild_dog", EntityType.VINDICATOR);
    }

    @GameTest(template = "empty", batch = "m_rat_evoker", timeoutTicks = 300)
    public static void ratHuntsEvoker(GameTestHelper helper) {
        hunts(helper, "rat", EntityType.EVOKER);
    }

    @GameTest(template = "empty", batch = "o_villager", timeoutTicks = 300)
    public static void wildDogHuntsVillager(GameTestHelper helper) {
        hunts(helper, "wild_dog", EntityType.VILLAGER);
    }

    @GameTest(template = "empty", batch = "p_golem", timeoutTicks = 300)
    public static void wildDogHuntsIronGolem(GameTestHelper helper) {
        hunts(helper, "wild_dog", EntityType.IRON_GOLEM);
    }

    /** Stands in for a bandit of Valarian Conquest: an entity nobody hunts, in the team of the bandits. */
    @GameTest(template = "empty", batch = "n_team", timeoutTicks = 300)
    public static void wildDogHuntsTheBanditTeam(GameTestHelper helper) {
        hunts(helper, "wild_dog", EntityType.SNOW_GOLEM, "Bandits");
    }

    private static void hunts(GameTestHelper helper, String animal, EntityType<? extends Mob> bandit) {
        hunts(helper, animal, bandit, null);
    }

    private static void hunts(GameTestHelper helper, String animal, EntityType<? extends Mob> bandit, String team) {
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
        if (team != null) {
            var scoreboard = helper.getLevel().getScoreboard();
            var existing = scoreboard.getPlayerTeam(team);
            scoreboard.addPlayerToTeam(victim.getStringUUID(), existing == null ? scoreboard.addPlayerTeam(team) : existing);
        }
        Mob hunter = (Mob) helper.spawn(ForgeRegistries.ENTITY_TYPES.getValue(id), animal.startsWith("bear") ? SPOT : new BlockPos(3, 2, 3));
        helper.succeedWhen(() -> {
            helper.assertTrue(victim.getLastHurtByMob() == hunter || victim.isDeadOrDying(), animal + " has not bitten, target " + hunter.getTarget());
        });
    }

    @GameTest(template = "empty", batch = "z_expecting", timeoutTicks = 200)
    public static void cowsCarryTheirYoung(GameTestHelper helper) {
        room(helper);
        com.wildcrowntweaks.Config.ANIMALS_EXPECT.set(1.0);
        var one = (net.minecraft.world.entity.animal.Cow) helper.spawnWithNoFreeWill(EntityType.COW, SPOT);
        var other = (net.minecraft.world.entity.animal.Cow) helper.spawnWithNoFreeWill(EntityType.COW, SPOT);
        one.spawnChildFromBreeding(helper.getLevel(), other);
        com.wildcrowntweaks.Config.ANIMALS_EXPECT.set(0.5);
        String key = com.wildcrowntweaks.mobs.Expecting.DATA;
        var mother = one.getPersistentData().contains(key) ? one : other;
        helper.assertTrue(mother.getPersistentData().contains(key), "nobody is pregnant");
        var around = mother.getBoundingBox().inflate(3);
        var cows = net.minecraft.world.entity.animal.Cow.class;
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(cows, around).size() == 2, "the calf is there at once");
        long left = mother.getPersistentData().getCompound(key).getLong("Until") - helper.getLevel().getDayTime();
        helper.assertTrue(left == 48000, "not two days: " + left);
        helper.assertTrue(mother.isPersistenceRequired(), "the mother may vanish");
        helper.assertTrue(!helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, around).isEmpty(), "no experience");
        helper.runAfterDelay(70, () -> {
            helper.assertTrue(mother.getPersistentData().contains(key), "too early");
            // As if somebody had set the clock back: the ticks of the game still count.
            mother.getPersistentData().getCompound(key).putLong("Until", Long.MAX_VALUE);
            mother.getPersistentData().getCompound(key).putLong("UntilTicks", 0);
        });
        helper.runAfterDelay(140, () -> {
            var all = helper.getLevel().getEntitiesOfClass(cows, around);
            helper.assertTrue(all.size() == 3 && all.stream().filter(cow -> cow.isBaby()).count() == 1, "no calf: " + all.size());
            helper.assertTrue(all.stream().filter(cow -> cow.isBaby()).allMatch(cow -> cow.isPersistenceRequired()), "the calf may vanish");
            all.forEach(Entity::discard);
            helper.succeed();
        });
    }
}
