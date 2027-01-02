package com.mcatogether.gametest;

import com.mcatogether.Act;
import com.mcatogether.Everyday;
import com.mcatogether.Mca;
import com.mcatogether.McaTogether;
import com.mcatogether.Scene;
import com.mcatogether.Scenes;
import com.mcatogether.Table;
import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import static com.mcatogether.gametest.TogetherGameTests.done;
import static com.mcatogether.gametest.TogetherGameTests.npc;
import static com.mcatogether.gametest.TogetherGameTests.player;
import static com.mcatogether.gametest.TogetherGameTests.room;

/** With the real Farmer's Delight and the real furniture of MrCrayfish. */
@GameTestHolder(McaTogether.ID)
@PrefixGameTestTemplate(false)
public final class DinnerGameTests {
    private static final String ARENA = "arena";

    private DinnerGameTests() {
    }

    private static Block block(String id) {
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id));
        if (block == null || block == Blocks.AIR) {
            throw new IllegalStateException("libs/ has no mod with " + id);
        }
        return block;
    }

    private static BlockState chair(Direction back) {
        return block("cfm:oak_chair").defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, back);
    }

    /** Two chairs across from each other. */
    private static void table(GameTestHelper helper, int x, int z, int wide) {
        helper.setBlock(new BlockPos(x - 1, 2, z), chair(Direction.WEST));
        for (int i = 0; i < wide; i++) {
            helper.setBlock(new BlockPos(x + i, 2, z), block("cfm:oak_table"));
        }
        helper.setBlock(new BlockPos(x + wide, 2, z), chair(Direction.EAST));
    }

    private static int count(GameTestHelper helper, Block what) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(1, 2, 1, 15, 5, 15)) {
            count += helper.getBlockState(pos).is(what) ? 1 : 0;
        }
        return count;
    }

    private static void nothingLeft(GameTestHelper helper) {
        for (Block each : new Block[]{block("farmersdelight:stove"), block("farmersdelight:cooking_pot"), Table.SETTING.get()}) {
            helper.assertTrue(count(helper, each) == 0, each + " stays");
        }
        var dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(new BlockPos(8, 3, 8))).inflate(7)).stream().map(ItemEntity::getItem)
                .filter(stack -> !ForgeRegistries.ITEMS.getKey(stack.getItem()).getNamespace().equals("minecraft") || stack.isEdible()).toList(); // the test rooms themselves drop buttons
        helper.assertTrue(dropped.isEmpty(), "dropped: " + dropped);
    }

    /** Counts what was seen, tick by tick. */
    private static final class Seen {
        int stove, pot, cooking, plates, sitting, eatenStanding, blocksWhileSitting, dishOnTheWay;
        double high;
        boolean ended;
    }

    private static Seen watch(GameTestHelper helper, VillagerEntityMCA npc) {
        Seen seen = new Seen();
        helper.onEachTick(() -> {
            Scene scene = Scenes.of(npc);
            int stoves = count(helper, block("farmersdelight:stove"));
            seen.stove = Math.max(seen.stove, stoves);
            seen.pot = Math.max(seen.pot, count(helper, block("farmersdelight:cooking_pot")));
            if (scene == null) {
                seen.ended |= seen.sitting > 0 || seen.eatenStanding > 0;
                seen.dishOnTheWay += npc.getMainHandItem().isEdible() ? 1 : 0;
                return;
            }
            switch (scene.act) {
                case COOK -> seen.cooking++;
                case EAT -> seen.eatenStanding++;
                case DINE, TABLE_MEAL, TABLE_DINNER -> {
                    seen.sitting++;
                    seen.blocksWhileSitting += stoves;
                    seen.plates = Math.max(seen.plates, count(helper, Table.SETTING.get()));
                    seen.high = npc.getY() - helper.absoluteVec(new Vec3(0, 2, 0)).y;
                }
                default -> {
                }
            }
        });
        return seen;
    }

    @GameTest(template = ARENA, timeoutTicks = 1200)
    public static void cooksSitsDownAndEats(GameTestHelper helper) {
        room(helper);
        table(helper, 11, 11, 1);
        VillagerEntityMCA npc = npc(helper, 4.5, 4.5, VillagerProfession.FARMER);
        Seen seen = watch(helper, npc);
        helper.runAfterDelay(5, () -> Everyday.begin(npc, Act.EAT));
        helper.succeedWhen(() -> {
            helper.assertTrue(seen.ended, "not done: cooking " + seen.cooking + ", sitting " + seen.sitting + ", standing " + seen.eatenStanding);
            helper.assertTrue(seen.stove == 1 && seen.cooking > 250, "cooked for " + seen.cooking + " with " + seen.stove);
            helper.assertTrue(seen.sitting > 250 && seen.eatenStanding == 0, "sat for " + seen.sitting);
            helper.assertTrue(seen.plates == 1 && seen.blocksWhileSitting == 0, "plates " + seen.plates + ", stoves " + seen.blocksWhileSitting);
            helper.assertTrue(Math.abs(seen.high - 0.625) < 0.01, "sits at " + seen.high);
            helper.assertTrue(seen.dishOnTheWay > 5, "the meal was not carried");
            helper.assertTrue(npc.getMainHandItem().isEmpty(), "keeps " + npc.getMainHandItem());
            helper.assertTrue(npc.onGround() && npc.getY() < helper.absoluteVec(new Vec3(0, 2.1, 0)).y, "still on the chair");
            nothingLeft(helper);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 1200)
    public static void twoEatAtOneTable(GameTestHelper helper) {
        room(helper);
        table(helper, 8, 11, 1);
        VillagerEntityMCA first = npc(helper, 4.5, 4.5, VillagerProfession.FARMER);
        VillagerEntityMCA second = npc(helper, 11.5, 4.5, VillagerProfession.FARMER);
        Seen one = watch(helper, first);
        Seen two = watch(helper, second);
        int[] both = {0};
        helper.onEachTick(() -> {
            BlockState on = helper.getBlockState(new BlockPos(8, 3, 11));
            if (on.is(Table.SETTING.get()) && on.getValue(BlockStateProperties.EAST) && on.getValue(BlockStateProperties.WEST)) {
                both[0]++;
            }
        });
        helper.runAfterDelay(5, () -> {
            Everyday.begin(first, Act.EAT);
            Everyday.begin(second, Act.EAT);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(one.ended && two.ended, "not done");
            helper.assertTrue(one.sitting > 250 && two.sitting > 250, "sat for " + one.sitting + " and " + two.sitting);
            helper.assertTrue(both[0] > 20, "never two plates at once: " + both[0]);
            nothingLeft(helper);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void withoutChairsTheyStand(GameTestHelper helper) {
        room(helper);
        // A chair without a table is no place for a meal.
        helper.setBlock(new BlockPos(11, 2, 11), chair(Direction.WEST));
        VillagerEntityMCA npc = npc(helper, 4.5, 4.5, VillagerProfession.FARMER);
        Seen seen = watch(helper, npc);
        helper.runAfterDelay(5, () -> Everyday.begin(npc, Act.EAT));
        helper.succeedWhen(() -> {
            helper.assertTrue(seen.ended && seen.eatenStanding > 60 && seen.sitting == 0 && seen.stove == 1, "standing " + seen.eatenStanding + ", sitting " + seen.sitting);
            helper.assertTrue(npc.getMainHandItem().isEmpty(), "keeps " + npc.getMainHandItem());
            nothingLeft(helper);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void theKitchenIsNotForOthers(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, 5.5, 8.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 5.5, VillagerProfession.FARMER);
        BlockPos[] stove = {null};
        helper.runAfterDelay(5, () -> Everyday.begin(npc, Act.EAT));
        helper.runAfterDelay(60, () -> {
            for (BlockPos pos : BlockPos.betweenClosed(1, 2, 1, 15, 2, 15)) {
                if (helper.getBlockState(pos).is(block("farmersdelight:stove"))) {
                    stove[0] = pos.immutable();
                }
            }
            helper.assertTrue(stove[0] != null, "no stove");
            helper.assertTrue(helper.getBlockState(stove[0]).getValue(BlockStateProperties.LIT), "the stove does not burn");
            player.gameMode.destroyBlock(helper.absolutePos(stove[0]));
        });
        helper.runAfterDelay(290, () -> {
            helper.assertTrue(player.getInventory().isEmpty(), "got something for it");
            nothingLeft(helper);
            done(helper, player);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void hurtWhileCooking(GameTestHelper helper) {
        room(helper);
        VillagerEntityMCA npc = npc(helper, 5.5, 5.5, VillagerProfession.FARMER);
        helper.runAfterDelay(5, () -> Everyday.begin(npc, Act.EAT));
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(count(helper, block("farmersdelight:stove")) == 1, "no stove");
            npc.hurt(helper.getLevel().damageSources().generic(), 1);
        });
        helper.runAfterDelay(104, () -> {
            helper.assertTrue(Scenes.of(npc) == null, "cooks on");
            helper.assertTrue(npc.getMainHandItem().isEmpty(), "keeps " + npc.getMainHandItem());
            nothingLeft(helper);
            helper.succeed();
        });
    }

    private static void dinner(GameTestHelper helper, Act act, int wide) {
        room(helper);
        table(helper, 8, 11, wide);
        ServerPlayer player = player(helper, 5.5, 3.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 5.5, VillagerProfession.FARMER);
        Mca.reward(npc, player, 60);
        if (act.who == Act.Who.PARTNER) {
            npc.getRelationships().marry(player);
        }
        int hearts = Mca.hearts(npc, player);
        Seen seen = watch(helper, npc);
        int[] candles = {0, 0};
        boolean[] came = {false};
        helper.onEachTick(() -> {
            int lit = 0;
            for (int i = 0; i < wide; i++) {
                BlockState on = helper.getBlockState(new BlockPos(8 + i, 3, 11));
                lit += on.is(Table.SETTING.get()) && on.getValue(BlockStateProperties.LIT) ? 1 : 0;
            }
            candles[0] = Math.max(candles[0], lit);
            // The player comes when the food is ready.
            if (seen.dishOnTheWay >= 200 && !came[0]) {
                came[0] = true;
                Vec3 near = helper.absoluteVec(new Vec3(8.5, 2, 9.3));
                player.teleportTo(helper.getLevel(), near.x, near.y, near.z, 0, 0);
            }
            Scene scene = Scenes.of(player);
            if (scene != null && scene.age <= 10) {
                candles[1]++;
            } else if (scene != null) {
                candles[1]++;
                helper.assertTrue(Math.abs(player.getY() - npc.getY()) < 0.3, "the player does not sit as high as the NPC");
                helper.assertTrue(Math.abs(player.position().distanceTo(npc.position()) - wide - 0.8) < 0.2, "sit " + player.position().distanceTo(npc.position()) + " apart");
            }
        });
        helper.runAfterDelay(5, () -> {
            player.setOnGround(true);
            if (act == Act.TABLE_DINNER) {
                Everyday.begin(npc, Act.EAT); // is already cooking: shares it
            }
            Scenes.ask(player, npc.getId(), act, 0);
            helper.assertTrue(Scenes.of(npc) != null, "does not cook");
        });
        helper.runAfterDelay(1150, () -> {
            helper.assertTrue(seen.cooking > 250 && seen.stove == 1, "cooked for " + seen.cooking);
            helper.assertTrue(candles[1] >= act.ticks - 5, "sat together for " + candles[1]);
            helper.assertTrue(candles[0] == (act == Act.TABLE_DINNER ? wide : 0), "candles: " + candles[0]);
            helper.assertTrue(seen.plates == wide, "tables laid: " + seen.plates);
            helper.assertTrue(Scenes.of(npc) == null && npc.getMainHandItem().isEmpty(), "does not end");
            helper.assertTrue(Mca.hearts(npc, player) > hearts, "no hearts");
            nothingLeft(helper);
            done(helper, player);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 1300)
    public static void dinnerWithAFriend(GameTestHelper helper) {
        dinner(helper, Act.TABLE_MEAL, 1);
    }

    @GameTest(template = ARENA, timeoutTicks = 1300)
    public static void romanticDinner(GameTestHelper helper) {
        dinner(helper, Act.TABLE_DINNER, 2);
    }

    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void noTableNoDinner(GameTestHelper helper) {
        room(helper);
        helper.setBlock(new BlockPos(11, 2, 11), chair(Direction.WEST));
        helper.setBlock(new BlockPos(12, 2, 11), block("cfm:oak_table")); // one chair is not enough for two
        ServerPlayer player = player(helper, 5.5, 3.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 5.5, VillagerProfession.FARMER);
        Mca.reward(npc, player, 60);
        helper.runAfterDelay(5, () -> Scenes.ask(player, npc.getId(), Act.TABLE_MEAL, 0));
        helper.runAfterDelay(15, () -> {
            helper.assertTrue(Scenes.of(npc) == null, "cooks without a table");
            done(helper, player);
        });
    }

    /** The building itself: every chair stands at a table, can be reached from the door, and there is room to cook. */
    @GameTest(template = ARENA, timeoutTicks = 1300)
    public static void tavern(GameTestHelper helper) {
        var level = helper.getLevel();
        var server = level.getServer();
        int all = 0;
        for (String style : new String[]{"plains", "desert", "savanna", "snowy", "taiga"}) {
            var pool = server.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL).get(new ResourceLocation("village/" + style + "/houses"));
            helper.assertTrue(pool != null, "no houses in " + style);
            var generator = level.getChunkSource().getGenerator();
            var village = server.registryAccess().registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation("village_" + style));
            int found = 0;
            for (int i = 0; i < 10; i++) {
                var start = village.generate(server.registryAccess(), generator, generator.getBiomeSource(), level.getChunkSource().randomState(), server.getStructureManager(),
                        100 + i, new net.minecraft.world.level.ChunkPos(50 * i, 40), 0, level, biome -> true);
                int here = (int) start.getPieces().stream().filter(piece -> piece.toString().contains(":tavern_")).count();
                helper.assertTrue(here < 2, here + " taverns in one village");
                found += here;
            }
            System.out.println("TAVERNS " + style + " " + found + " in 10 villages");
            all += found;
        }
        helper.assertTrue(all >= 35, "only " + all + " taverns in 50 villages");
        room(helper);
        for (BlockPos pos : BlockPos.betweenClosed(1, 8, 1, 15, 8, 15)) {
            helper.setBlock(pos, Blocks.AIR);
        }
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 3));
        server.getStructureManager().get(McaTogether.id("tavern_plains")).orElseThrow().placeInWorld(level, at, at, new StructurePlaceSettings(), level.random, 2);
        int seats = 0;
        for (BlockPos pos : BlockPos.betweenClosed(at, at.offset(12, 3, 9))) {
            if (level.getBlockState(pos).is(Table.CHAIRS)) {
                Table.Seat seat = Table.seat(level, pos);
                helper.assertTrue(seat != null && Table.opposite(level, seat) != null, "a chair without a table at " + pos.subtract(at));
                seats++;
            }
        }
        helper.assertTrue(seats == 8, seats + " chairs");
        // From the door to a chair, with the food cooked in there.
        VillagerEntityMCA npc = npc(helper, 6.5, 8.5, VillagerProfession.FARMER);
        Seen seen = watch(helper, npc);
        helper.runAfterDelay(20, () -> Everyday.begin(npc, Act.EAT));
        helper.succeedWhen(() -> {
            helper.assertTrue(seen.ended && seen.cooking > 250 && seen.sitting > 250, "cooking " + seen.cooking + ", sitting " + seen.sitting + ", standing " + seen.eatenStanding);
            nothingLeft(helper);
        });
    }
}
