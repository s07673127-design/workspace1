package com.livingvillages.gametest;

import com.livingvillages.LivingVillages;
import com.livingvillages.compat.McaBridge;
import com.livingvillages.config.VillageConfig;
import com.livingvillages.golem.GolemCare;
import com.livingvillages.village.Village;
import com.livingvillages.village.VillageData;
import com.livingvillages.village.VillageEvents;
import com.livingvillages.work.HeldTool;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Real villagers in a real world. The same tests run without MCA (vanilla villagers) and with MCA (its villagers).
 * Every test has its own batch, so they run one after another and never see each other's village.
 */
@GameTestHolder(LivingVillages.ID)
@PrefixGameTestTemplate(false)
public final class VillageGameTests {
    private static final int R = 24;
    private static final boolean MCA = ModList.get().isLoaded("mca");

    // --- helpers ------------------------------------------------------------------------------------------------

    /** Printed every ten seconds with -Dlv.debug=true, to see why a test waits. */
    private static void debug(Arena a) {
        if (!Boolean.getBoolean("lv.debug") || a.helper.getTick() % 200 != 100) {
            return;
        }
        StringBuilder out = new StringBuilder("DEBUG tick " + a.helper.getTick() + " villages " + a.data.villages().size());
        a.data.villages().forEach(v -> out.append(" area ").append(v.minX() - a.o.getX()).append("..").append(v.maxX() - a.o.getX())
                .append(" places ").append(v.places().size()).append(" jobs ").append(v.jobs().size()).append(" damage ").append(v.damageCount()));
        for (Entity e : a.level.getEntities((Entity) null, new AABB(a.o).inflate(40), e -> e instanceof Mob)) {
            out.append(" | ").append(e.getType().toShortString()).append(' ').append(e.blockPosition().subtract(a.o).toShortString())
                    .append(" hp ").append(((Mob) e).getHealth());
            if (e instanceof Villager v) {
                var goal = VillageEvents.goal(v);
                out.append(' ').append(v.getBrain().getActiveNonCoreActivity().map(Object::toString).orElse("-")).append(' ')
                        .append(goal == null ? "no goal" : goal.job() == null ? "no job" : goal.job().role()).append(" prof ")
                        .append(v.getVillagerData().getProfession()).append(" busy ").append(McaBridge.isBusy(v));
            }
        }
        System.out.println(out);
    }

    private static final class Arena {
        final GameTestHelper helper;
        final ServerLevel level;
        final BlockPos o;
        final VillageData data;

        Arena(GameTestHelper helper, long time) {
            this.helper = helper;
            level = helper.getLevel();
            o = helper.absolutePos(new BlockPos(1, 2, 1));
            data = VillageData.get(level);
            List.copyOf(data.villages()).forEach(data::remove);
            level.setDayTime(time);
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            for (int x = -R; x <= R; x += 8) {
                for (int z = -R; z <= R; z += 8) {
                    level.setChunkForced((o.getX() + x) >> 4, (o.getZ() + z) >> 4, true);
                }
            }
            for (Entity e : level.getEntities((Entity) null, new AABB(o).inflate(R * 3), e -> !(e instanceof Player))) {
                e.discard();
            }
            for (BlockPos p : BlockPos.betweenClosed(o.offset(-R, -4, -R), o.offset(R, 9, R))) {
                int y = p.getY() - o.getY();
                level.setBlock(p, (y < -1 ? Blocks.DIRT : y == -1 ? Blocks.GRASS_BLOCK : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            VillageConfig.WORKERS.set(true);
            VillageConfig.REPAIR_DELAY.set(0);
            VillageConfig.JOB_COOLDOWN.set(1);
            VillageConfig.COLUMNS_PER_SECOND.set(2000);
            VillageConfig.WALLS.set(false);
            VillageConfig.GOLEM_REPAIR_COOLDOWN.set(60);
            VillageConfig.HEALS_PER_DAY.set(6);
            VillageConfig.BOAT_REASON_SECONDS.set(5);
            VillageConfig.BOAT_MAX_SECONDS.set(10);
            helper.onEachTick(() -> debug(this));
        }

        BlockPos at(int x, int y, int z) {
            return o.offset(x, y, z);
        }

        void set(int x, int y, int z, Block block) {
            level.setBlockAndUpdate(at(x, y, z), block.defaultBlockState());
        }

        boolean is(int x, int y, int z, Block block) {
            return level.getBlockState(at(x, y, z)).is(block);
        }

        /** A bell makes the place a village. */
        Village village() {
            set(0, 0, 0, Blocks.BELL);
            return data.create(at(0, 0, 0));
        }

        Villager villager(VillagerProfession job, int x, int z) {
            EntityType<?> type = MCA ? BuiltInRegistries.ENTITY_TYPE.get(new ResourceLocation("mca", "female_villager")) : EntityType.VILLAGER;
            Villager v = (Villager) type.create(level);
            v.moveTo(o.getX() + x + 0.5, o.getY(), o.getZ() + z + 0.5, 0, 0);
            v.finalizeSpawn(level, level.getCurrentDifficultyAt(v.blockPosition()), MobSpawnType.COMMAND, null, null);
            v.setAge(0);
            v.setVillagerData(v.getVillagerData().setProfession(job).setLevel(2));
            v.setPersistenceRequired();
            level.addFreshEntity(v);
            v.refreshBrain(level);
            return v;
        }

        void workplace(Villager v, int x, int z, Block block) {
            set(x, 0, z, block);
            v.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(level.dimension(), at(x, 0, z)));
        }

        Player player() {
            return helper.makeMockSurvivalPlayer();
        }

        void playerPlaces(BlockPos pos, Block block) {
            BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            MinecraftForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(before, level.getBlockState(pos.below()), player()));
        }

        void playerBreaks(BlockPos pos) {
            MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, level.getBlockState(pos), player()));
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
    }

    // --- workers ------------------------------------------------------------------------------------------------

    @GameTest(template = "empty", batch = "garden", timeoutTicks = 1500)
    public static void gardenerMowsAndReplants(GameTestHelper h) {
        Arena a = new Arena(h, 3000);
        a.village();
        for (int i = 2; i < 6; i++) {
            a.set(i, 0, 3, Blocks.GRASS);
            // The last one was trampled.
            a.set(i, -1, -4, i == 4 ? Blocks.DIRT : Blocks.FARMLAND);
            a.set(i, -1, -5, Blocks.WATER);
        }
        a.set(2, 0, -4, Blocks.CARROTS);
        a.playerPlaces(a.at(6, 0, 3), Blocks.GRASS);
        Villager v = a.villager(VillagerProfession.FARMER, -2, 0);
        AtomicBoolean hoe = new AtomicBoolean();
        h.onEachTick(() -> hoe.compareAndSet(false, v.getItemInHand(McaBridge.toolHand(v)).is(Items.IRON_HOE)));
        h.succeedWhen(() -> {
            for (int i = 2; i < 6; i++) {
                h.assertTrue(a.is(i, 0, 3, Blocks.AIR), "Grass is still there");
                h.assertTrue(a.is(i, 0, -4, Blocks.CARROTS), "Farmland was not replanted with its neighbour's crop");
            }
            h.assertTrue(hoe.get(), "No hoe was used");
            h.assertTrue(a.is(6, 0, 3, Blocks.GRASS), "The player's grass was mown");
        });
    }

    @GameTest(template = "empty", batch = "road", timeoutTicks = 1500)
    public static void roadIsRepaired(GameTestHelper h) {
        Arena a = new Arena(h, 3000);
        a.village();
        for (int x = -8; x <= 8; x++) {
            for (int z = 4; z <= 6; z++) {
                a.set(x, -1, z, Blocks.DIRT_PATH);
            }
        }
        // Never seen by the mod: a grassed gap and a hole two blocks deep. Seen: a piece broken by a player.
        a.set(0, -1, 5, Blocks.GRASS_BLOCK);
        a.set(4, -1, 5, Blocks.AIR);
        a.set(4, -2, 5, Blocks.AIR);
        a.playerBreaks(a.at(-5, -1, 4));
        // Here the player put something of their own. It must stay.
        a.set(-2, -1, 5, Blocks.AIR);
        a.playerPlaces(a.at(-2, -1, 5), Blocks.OAK_PLANKS);
        a.villager(VillagerProfession.MASON, 0, 2);
        h.succeedWhen(() -> {
            h.assertTrue(a.is(0, -1, 5, Blocks.DIRT_PATH), "Grassed gap not repaired");
            h.assertTrue(a.is(4, -1, 5, Blocks.DIRT_PATH) && a.is(4, -2, 5, Blocks.DIRT), "Hole not repaired");
            h.assertTrue(a.is(-5, -1, 4, Blocks.DIRT_PATH), "Broken piece not repaired");
            h.assertTrue(a.is(-2, -1, 5, Blocks.OAK_PLANKS), "Player block replaced");
        });
    }

    @GameTest(template = "empty", batch = "crater", timeoutTicks = 4000)
    public static void creeperHoleIsFilled(GameTestHelper h) {
        Arena a = new Arena(h, 1500);
        Village village = a.village();
        for (int x = 4; x <= 10; x++) {
            a.set(x, 0, 8, Blocks.OAK_FENCE);
        }
        a.set(7, 0, 5, Blocks.IRON_BLOCK);
        a.playerPlaces(a.at(6, 0, 7), Blocks.OAK_PLANKS);
        a.level.explode(null, a.o.getX() + 7.5, a.o.getY() + 0.2, a.o.getZ() + 6.5, 3.0F, Level.ExplosionInteraction.MOB);
        h.assertTrue(village.damageCount() > 10, "Only " + village.damageCount() + " damaged blocks noticed");
        h.assertTrue(a.is(7, -1, 6, Blocks.AIR), "The explosion made no hole");
        a.villager(VillagerProfession.MASON, 2, 2);
        a.villager(VillagerProfession.NONE, 2, 4);
        h.succeedWhen(() -> {
            for (int x = 2; x <= 12; x++) {
                for (int z = 2; z <= 12; z++) {
                    for (int y = -4; y <= -1; y++) {
                        h.assertTrue(a.level.getBlockState(a.at(x, y, z)).isSolidRender(a.level, a.at(x, y, z)), "Still a hole at " + x + " " + y + " " + z);
                    }
                }
            }
            for (int x = 4; x <= 10; x++) {
                h.assertTrue(a.is(x, 0, 8, Blocks.OAK_FENCE), "Fence not repaired at " + x);
            }
            h.assertFalse(a.is(6, 0, 7, Blocks.OAK_PLANKS), "A destroyed player block was duplicated");
        });
    }

    @GameTest(template = "empty", batch = "wall", timeoutTicks = 6000)
    public static void wallIsBuiltWithGates(GameTestHelper h) {
        Arena a = new Arena(h, 500);
        VillageConfig.WALLS.set(true);
        Village village = a.village();
        // A road leaves the village towards +x, and a player built something in the way of the wall.
        for (int x = 1; x <= 20; x++) {
            a.set(x, -1, 4, Blocks.DIRT_PATH);
        }
        a.playerPlaces(a.at(-6, 0, -14), Blocks.OAK_PLANKS);
        a.villager(VillagerProfession.MASON, -9, -10);
        h.succeedWhen(() -> {
            int blocks = 0;
            for (BlockPos p : BlockPos.betweenClosed(a.at(-20, 0, -20), a.at(20, 3, 20))) {
                if (a.level.getBlockState(p).is(Blocks.COBBLESTONE) || a.level.getBlockState(p).is(Blocks.COBBLESTONE_WALL)) {
                    blocks++;
                }
            }
            h.assertTrue(blocks >= 40, "Only " + blocks + " wall blocks");
            h.assertTrue(village.supplies().blocks() <= VillageConfig.BLOCKS_PER_DAY.get() - 40, "Building cost nothing");
            h.assertTrue(a.is(0, 0, -14, Blocks.AIR), "The gate is closed");
            h.assertTrue(a.is(-6, 0, -14, Blocks.OAK_PLANKS) && a.is(-7, 0, -14, Blocks.AIR), "Player area was built on");
            VillageConfig.WALLS.set(false);
        });
    }

    @GameTest(template = "empty", batch = "patrol", timeoutTicks = 2500)
    public static void guardLightsDarkPlaces(GameTestHelper h) {
        Arena a = new Arena(h, 13000);
        Village village = a.village();
        for (int x = -8; x <= 8; x++) {
            a.set(x, -1, 4, Blocks.DIRT_PATH);
        }
        Villager v = a.villager(guard(), 2, 2);
        AtomicBoolean torch = new AtomicBoolean();
        h.onEachTick(() -> torch.compareAndSet(false, v.isHolding(Items.TORCH)));
        h.succeedWhen(() -> {
            int torches = 0;
            for (BlockPos p : BlockPos.betweenClosed(a.at(-20, 0, -20), a.at(20, 2, 20))) {
                if (a.level.getBlockState(p).is(Blocks.TORCH)) {
                    torches++;
                    h.assertFalse(a.level.getBlockState(p.below()).is(Blocks.DIRT_PATH), "A torch stands on the road");
                }
            }
            h.assertTrue(torches >= 2, "Only " + torches + " torches");
            h.assertTrue(torch.get(), "The guard carried no torch");
            h.assertTrue(village.supplies().torches() <= VillageConfig.TORCHES_PER_DAY.get() - torches, "Torches were free");
        });
    }

    @GameTest(template = "empty", batch = "shift", timeoutTicks = 1500)
    public static void guardGoesHomeAfterTheShift(GameTestHelper h) {
        Arena a = new Arena(h, 17500);
        a.village();
        Villager v = a.villager(guard(), 6, 6);
        a.level.setBlockAndUpdate(a.at(-8, 0, -8), Blocks.RED_BED.defaultBlockState());
        v.getBrain().setMemory(MemoryModuleType.HOME, GlobalPos.of(a.level.dimension(), a.at(-8, 0, -8)));
        AtomicBoolean worked = new AtomicBoolean();
        h.onEachTick(() -> {
            if (VillageEvents.goal(v).job() != null && worked.compareAndSet(false, true)) {
                a.level.setDayTime(18000);
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(worked.get(), "Never on patrol");
            h.assertTrue(VillageEvents.goal(v).job() == null, "Still on patrol");
            h.assertTrue(v.blockPosition().closerThan(a.at(-8, 0, -8), 5), "Not at home");
            h.assertFalse(v.isHolding(Items.TORCH), "Still holds the torch");
        });
    }

    @GameTest(template = "empty", batch = "fight", timeoutTicks = 1500)
    public static void guardMeetsMonsters(GameTestHelper h) {
        Arena a = new Arena(h, 13000);
        a.village();
        a.villager(guard(), 0, 3);
        IronGolem golem = EntityType.IRON_GOLEM.create(a.level);
        golem.moveTo(Vec3.atBottomCenterOf(a.at(-10, 0, 0)));
        a.level.addFreshEntity(golem);
        Zombie zombie = EntityType.ZOMBIE.create(a.level);
        zombie.moveTo(Vec3.atBottomCenterOf(a.at(8, 0, 3)));
        zombie.setPersistenceRequired();
        a.level.addFreshEntity(zombie);
        h.succeedWhen(() -> h.assertFalse(zombie.isAlive(), "The zombie is still there"));
    }

    @GameTest(template = "empty", batch = "fishing", timeoutTicks = 6000)
    public static void fishermanFillsTheBarrel(GameTestHelper h) {
        Arena a = new Arena(h, 1500);
        a.village();
        for (int x = 8; x <= 14; x++) {
            for (int z = -4; z <= 4; z++) {
                a.set(x, -1, z, Blocks.WATER);
            }
        }
        Villager v = a.villager(VillagerProfession.FISHERMAN, 2, 2);
        a.workplace(v, -4, 0, Blocks.BARREL);
        AtomicBoolean rod = new AtomicBoolean();
        h.onEachTick(() -> rod.compareAndSet(false, v.isHolding(Items.FISHING_ROD)));
        h.succeedWhen(() -> {
            BarrelBlockEntity barrel = (BarrelBlockEntity) a.level.getBlockEntity(a.at(-4, 0, 0));
            int fish = 0;
            for (int i = 0; i < barrel.getContainerSize(); i++) {
                fish += barrel.getItem(i).getCount();
            }
            h.assertTrue(fish >= 4, "Only " + fish + " fish in the barrel");
            h.assertTrue(rod.get(), "No fishing rod");
            h.assertFalse(v.isHolding(Items.FISHING_ROD), "The rod was kept");
        });
    }

    @GameTest(template = "empty", batch = "healing", timeoutTicks = 1500)
    public static void healerTreatsWithLimitedSupplies(GameTestHelper h) {
        Arena a = new Arena(h, 3000);
        VillageConfig.HEALS_PER_DAY.set(1);
        a.village();
        Villager healer = a.villager(VillagerProfession.CLERIC, 0, 4);
        Villager one = a.villager(VillagerProfession.LIBRARIAN, 9, 4);
        Villager two = a.villager(VillagerProfession.LIBRARIAN, -9, 4);
        one.setHealth(5);
        two.setHealth(8);
        AtomicBoolean potion = new AtomicBoolean();
        h.onEachTick(() -> potion.compareAndSet(false, healer.isHolding(Items.POTION)));
        h.runAtTickTime(900, () -> {
            h.assertTrue(potion.get(), "No potion was used");
            h.assertTrue(one.getHealth() >= 11, "The worst patient was not treated: " + one.getHealth());
            h.assertTrue(two.getHealth() < 14, "More treatments than supplies: " + two.getHealth());
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "playerheal", timeoutTicks = 1200)
    public static void healerTreatsPlayers(GameTestHelper h) {
        Arena a = new Arena(h, 3000);
        a.village();
        Player p = a.player();
        p.moveTo(Vec3.atBottomCenterOf(a.at(8, 0, 4)));
        p.setHealth(4);
        a.level.addFreshEntity(p);
        a.villager(VillagerProfession.CLERIC, 0, 4);
        h.succeedWhen(() -> {
            h.assertTrue(p.getHealth() >= 10, "Not treated: " + p.getHealth());
            p.discard();
        });
    }

    // --- golems -------------------------------------------------------------------------------------------------

    @GameTest(template = "empty", batch = "smith", timeoutTicks = 1500)
    public static void toolsmithRepairsGolemWithIron(GameTestHelper h) {
        Arena a = new Arena(h, 3000);
        VillageConfig.IRON_PER_DAY.set(0);
        a.village();
        Villager smith = a.villager(VillagerProfession.TOOLSMITH, 0, 4);
        a.workplace(smith, -3, 4, Blocks.SMITHING_TABLE);
        a.set(-3, 0, 5, Blocks.BARREL);
        BarrelBlockEntity barrel = (BarrelBlockEntity) a.level.getBlockEntity(a.at(-3, 0, 5));
        barrel.setItem(0, new ItemStack(Items.IRON_INGOT, 2));
        IronGolem golem = EntityType.IRON_GOLEM.create(a.level);
        golem.moveTo(Vec3.atBottomCenterOf(a.at(10, 0, 4)));
        golem.setHealth(30);
        a.level.addFreshEntity(golem);
        h.succeedWhen(() -> {
            h.assertTrue(golem.getHealth() == 80, "Two ingots should give 80 health, not " + golem.getHealth());
            h.assertTrue(barrel.isEmpty(), "The iron was not used");
            h.assertFalse(GolemCare.needsRepair(golem), "No pause after the repair");
            VillageConfig.IRON_PER_DAY.set(4);
        });
    }

    private static Zombie onPillar(Arena a, int x, int z, int height) {
        for (int y = 0; y < height; y++) {
            a.set(x, y, z, Blocks.STONE);
        }
        Zombie z1 = EntityType.ZOMBIE.create(a.level);
        z1.moveTo(Vec3.atBottomCenterOf(a.at(x, height, z)));
        z1.setPersistenceRequired();
        z1.setNoAi(true);
        a.level.addFreshEntity(z1);
        return z1;
    }

    @GameTest(template = "empty", batch = "pillar", timeoutTicks = 1500)
    public static void golemFindsAnotherWayUp(GameTestHelper h) {
        Arena a = new Arena(h, 13000);
        Zombie enemy = onPillar(a, 0, 0, 3);
        // A broad ramp behind the pillar ends two blocks beside the enemy.
        for (int i = 0; i < 3; i++) {
            for (int z = -2; z <= 2; z++) {
                for (int y = 0; y <= i; y++) {
                    for (int d = 0; d < (i == 2 ? 4 : 3); d++) {
                        a.set(i == 2 ? 2 + d : 11 - i * 3 - d, y, z, Blocks.STONE);
                    }
                }
            }
        }
        IronGolem golem = EntityType.IRON_GOLEM.create(a.level);
        golem.moveTo(Vec3.atBottomCenterOf(a.at(-6, 0, 0)));
        a.level.addFreshEntity(golem);
        golem.setTarget(enemy);
        h.succeedWhen(() -> h.assertFalse(enemy.isAlive(), "The enemy still laughs from the pillar, golem at " + golem.blockPosition().subtract(a.o)));
    }

    @GameTest(template = "empty", batch = "pillar2", timeoutTicks = 1300)
    public static void golemDoesNotWaitBelow(GameTestHelper h) {
        Arena a = new Arena(h, 13000);
        Zombie enemy = onPillar(a, 0, 0, 4);
        IronGolem golem = EntityType.IRON_GOLEM.create(a.level);
        golem.moveTo(Vec3.atBottomCenterOf(a.at(-4, 0, 0)));
        a.level.addFreshEntity(golem);
        golem.setTarget(enemy);
        int[] below = {0};
        h.onEachTick(() -> {
            double dx = golem.getX() - enemy.getX();
            double dz = golem.getZ() - enemy.getZ();
            if (h.getTick() > 100 && dx * dx + dz * dz < 2.5 * 2.5) {
                below[0]++;
            }
        });
        h.runAtTickTime(1200, () -> {
            h.assertTrue(below[0] < 100, "The golem stood below the pillar for " + below[0] + " ticks");
            h.succeed();
        });
    }

    // --- boats --------------------------------------------------------------------------------------------------

    private static Boat boat(Arena a, Villager v, int x, int z) {
        Boat boat = new Boat(a.level, a.o.getX() + x + 0.5, a.o.getY(), a.o.getZ() + z + 0.5);
        a.level.addFreshEntity(boat);
        h(v.startRiding(boat, true));
        return boat;
    }

    private static void h(boolean ok) {
        if (!ok) {
            throw new IllegalStateException("Could not board");
        }
    }

    @GameTest(template = "empty", batch = "boat", timeoutTicks = 900)
    public static void villagerLeavesBoatAndStaysOut(GameTestHelper h) {
        Arena a = new Arena(h, 3000);
        a.village();
        Villager v = a.villager(VillagerProfession.LIBRARIAN, 5, 5);
        boat(a, v, 5, 5);
        h.runAtTickTime(60, () -> h.assertTrue(v.isPassenger(), "Left at once"));
        h.runAtTickTime(300, () -> h.assertFalse(v.isPassenger(), "Still in the boat"));
        h.runAtTickTime(700, () -> {
            h.assertFalse(v.isPassenger(), "Pulled back into the boat");
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "boat2", timeoutTicks = 900)
    public static void villagerReachesTheShore(GameTestHelper h) {
        Arena a = new Arena(h, 3000);
        for (int x = 2; x <= 14; x++) {
            for (int z = -6; z <= 6; z++) {
                a.set(x, -1, z, Blocks.WATER);
                a.set(x, -2, z, Blocks.WATER);
            }
        }
        Villager v = a.villager(VillagerProfession.LIBRARIAN, 6, 0);
        boat(a, v, 6, 0);
        h.succeedWhen(() -> {
            h.assertFalse(v.isPassenger(), "Still in the boat");
            h.assertTrue(v.onGround() && !v.isInWater(), "Not on land");
        });
    }

    @GameTest(template = "empty", batch = "boat3", timeoutTicks = 900)
    public static void rideWithPlayerIsNotInterrupted(GameTestHelper h) {
        Arena a = new Arena(h, 3000);
        a.village();
        Villager v = a.villager(VillagerProfession.LIBRARIAN, 5, 5);
        Boat boat = boat(a, v, 5, 5);
        Player p = a.player();
        p.moveTo(boat.position());
        a.level.addFreshEntity(p);
        h(p.startRiding(boat, true));
        h.runAtTickTime(600, () -> {
            h.assertTrue(v.getVehicle() == boat, "The villager jumped out during the ride");
            p.stopRiding();
            p.discard();
        });
        h.runAtTickTime(850, () -> {
            h.assertFalse(v.isPassenger(), "Still in the boat after the ride");
            h.succeed();
        });
    }

    // --- rules --------------------------------------------------------------------------------------------------

    @GameTest(template = "empty", batch = "tool", timeoutTicks = 1200)
    public static void lentToolIsNeverKeptOrDropped(GameTestHelper h) {
        Arena a = new Arena(h, 3000);
        Villager v = a.villager(VillagerProfession.LIBRARIAN, 3, 3);
        InteractionHand hand = McaBridge.toolHand(v);
        v.setItemInHand(hand, new ItemStack(Items.BOOK));
        HeldTool.give(v, new ItemStack(Items.IRON_HOE), false);
        h.assertTrue(v.isHolding(Items.IRON_HOE), "No tool");
        // Saved in the middle of the work and loaded again.
        net.minecraft.nbt.CompoundTag saved = new net.minecraft.nbt.CompoundTag();
        h.assertTrue(v.saveAsPassenger(saved), "Not saved");
        v.discard();
        Villager loaded = (Villager) EntityType.loadEntityRecursive(saved, a.level, e -> {
            e.setUUID(UUID.randomUUID());
            return e;
        });
        a.level.addFreshEntity(loaded);
        h.assertTrue(loaded.getItemInHand(hand).is(Items.BOOK), "The book did not come back: " + loaded.getItemInHand(hand));
        for (int i = 0; i < 30; i++) {
            Villager w = a.villager(VillagerProfession.LIBRARIAN, 3, 3);
            HeldTool.give(w, new ItemStack(Items.IRON_HOE), false);
            w.hurt(a.level.damageSources().generic(), 1000);
        }
        h.assertTrue(a.level.getEntitiesOfClass(ItemEntity.class, new AABB(a.o).inflate(20), i -> i.getItem().is(Items.IRON_HOE)).isEmpty(), "A tool was dropped");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "off", timeoutTicks = 700)
    public static void switchedOffMeansOff(GameTestHelper h) {
        Arena a = new Arena(h, 3000);
        VillageConfig.WORKERS.set(false);
        a.village();
        a.set(4, 0, 3, Blocks.GRASS);
        Villager v = a.villager(VillagerProfession.FARMER, 0, 3);
        h.onEachTick(() -> h.assertTrue(VillageEvents.goal(v).job() == null, "Works although switched off"));
        h.runAtTickTime(600, () -> {
            h.assertTrue(a.is(4, 0, 3, Blocks.GRASS), "Grass was mown");
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "limit", timeoutTicks = 1200)
    public static void workersPerVillageAreLimited(GameTestHelper h) {
        Arena a = new Arena(h, 3000);
        int before = VillageConfig.MAX_WORKERS.get();
        VillageConfig.MAX_WORKERS.set(3);
        Village village = a.village();
        for (int x = -10; x <= 10; x++) {
            for (int z = 4; z <= 10; z++) {
                a.set(x, 0, z, Blocks.GRASS);
            }
        }
        for (int i = 0; i < 8; i++) {
            a.villager(VillagerProfession.FARMER, i - 4, 2);
        }
        int[] most = {0};
        h.onEachTick(() -> {
            most[0] = Math.max(most[0], village.jobs().size());
            h.assertTrue(village.jobs().size() <= 2, "Too many workers: " + village.jobs().size());
        });
        h.runAtTickTime(800, () -> {
            VillageConfig.MAX_WORKERS.set(before);
            h.assertTrue(most[0] == 2, "Never two at once");
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "mca", timeoutTicks = 1200)
    public static void mcaOrdersComeFirst(GameTestHelper h) {
        if (!MCA) {
            h.succeed();
            return;
        }
        Arena a = new Arena(h, 3000);
        a.village();
        for (int x = 2; x < 8; x++) {
            a.set(x, 0, 3, Blocks.GRASS);
        }
        Villager v = a.villager(VillagerProfession.FARMER, 0, 3);
        Class<?> before = v.getClass();
        Player p = a.player();
        try {
            Object brain = v.getClass().getMethod("getVillagerBrain").invoke(v);
            Class<?> state = brain.getClass().getMethod("getMoveState").getReturnType();
            Object stay = state.getField("STAY").get(null);
            Object move = state.getField("MOVE").get(null);
            var set = brain.getClass().getMethod("setMoveState", state, Player.class);
            set.invoke(brain, stay, p);
            h.assertTrue(McaBridge.isUnderOrders(v), "The order was not noticed");
            BlockPos where = v.blockPosition();
            h.runAtTickTime(500, () -> {
                h.assertTrue(a.is(4, 0, 3, Blocks.GRASS) && v.blockPosition().closerThan(where, 2), "Worked although told to stay");
                try {
                    set.invoke(brain, move, p);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            });
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        h.runAtTickTime(1150, () -> {
            h.assertTrue(a.is(4, 0, 3, Blocks.AIR), "No work after the order was lifted");
            h.assertTrue(v.getClass() == before && McaBridge.isMca(v), "The villager was replaced");
            h.succeed();
        });
    }

    private static VillagerProfession guard() {
        return MCA ? BuiltInRegistries.VILLAGER_PROFESSION.get(new ResourceLocation("mca", "guard")) : VillagerProfession.WEAPONSMITH;
    }
}
