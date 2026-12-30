package com.modpackoptimizer.gametest;

import com.modpackoptimizer.ModpackOptimizer;
import com.modpackoptimizer.fix.PlayerChecks;
import com.modpackoptimizer.WeakPcProfile;
import com.modpackoptimizer.fix.SharedTerrain;
import com.modpackoptimizer.fix.StateAnswers;
import com.modpackoptimizer.fix.StateCache;
import com.modpackoptimizer.fix.TreesLock;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ModpackOptimizer.ID)
@PrefixGameTestTemplate(false)
public final class OptimizerTests {
    @GameTest(template = "empty")
    public static void combinedPredicatesAnswerAsBefore(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(at, Blocks.SAND.defaultBlockState());
        level.setBlockAndUpdate(at.above(), Blocks.AIR.defaultBlockState());
        BlockPredicate sand = BlockPredicate.matchesBlocks(Blocks.SAND);
        BlockPredicate clay = BlockPredicate.matchesBlocks(Blocks.CLAY);
        BlockPredicate airAbove = BlockPredicate.matchesBlocks(new Vec3i(0, 1, 0), Blocks.AIR);
        check(helper, BlockPredicate.allOf(sand, airAbove).test(level, at), "all of: both hold");
        check(helper, !BlockPredicate.allOf(sand, clay).test(level, at), "all of: one fails");
        check(helper, BlockPredicate.anyOf(clay, sand).test(level, at), "any of: one holds");
        check(helper, !BlockPredicate.anyOf(clay, BlockPredicate.not(sand)).test(level, at), "any of: none holds");
        level.setBlockAndUpdate(at.above(), Blocks.STONE.defaultBlockState());
        check(helper, !BlockPredicate.allOf(sand, airAbove).test(level, at), "a changed block is seen");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void cacheDropsWrittenBlocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(at, Blocks.SAND.defaultBlockState());
        StateCache cache = new StateCache();
        cache.open();
        check(helper, cache.get(level, at).is(Blocks.SAND), "first read");
        level.setBlockAndUpdate(at, Blocks.CLAY.defaultBlockState());
        check(helper, cache.get(level, at).is(Blocks.SAND), "a second read comes from the cache");
        cache.written(at);
        check(helper, cache.get(level, at).is(Blocks.CLAY), "a reported write is seen");
        check(helper, StateCache.of(level) == null, "the live world is never cached");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void answersAreForgottenWhenTagsChange(GameTestHelper helper) {
        StateAnswers answers = new StateAnswers();
        var sand = Blocks.SAND.defaultBlockState();
        check(helper, answers.find(sand) == null, "nothing known at first");
        answers.put(sand, true, StateAnswers.age());
        check(helper, answers.find(sand) != null && answers.find(sand).value(), "remembered");
        check(helper, answers.find(Blocks.CLAY.defaultBlockState()) == null, "another block is another question");
        StateAnswers.forgetAll();
        check(helper, answers.find(sand) == null, "forgotten");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void checksAreRepeatedAfterTimeOrMovement(GameTestHelper helper) {
        var pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        PlayerChecks<Integer> checks = new PlayerChecks<>(10);
        AtomicInteger calls = new AtomicInteger();
        BlockPos at = pig.blockPosition();
        pig.tickCount = 100;
        checks.get(pig, at, calls::incrementAndGet);
        pig.tickCount = 109;
        check(helper, checks.get(pig, at, calls::incrementAndGet) == 1, "remembered for 10 ticks");
        check(helper, checks.get(pig, at.above(), calls::incrementAndGet) == 2, "asked again in another block");
        pig.tickCount = 119;
        check(helper, checks.get(pig, at.above(), calls::incrementAndGet) == 3, "asked again after 10 ticks");
        pig.tickCount = 0;
        check(helper, checks.get(pig, at.above(), calls::incrementAndGet) == 4, "asked again when the tick count starts over");
        helper.succeed();
    }

    /** Test ticks run faster than real time, hence the long limit. The holder's unlock never comes, as when Tan's Huge Trees waits for a server that waits for it. */
    @GameTest(template = "empty", timeoutTicks = 200000)
    public static void forgottenLockOpensByItself(GameTestHelper helper) {
        Thread holder = new Thread(TreesLock::lock, "lock holder");
        holder.start();
        AtomicInteger passed = new AtomicInteger();
        Thread waiter = new Thread(() -> {
            try {
                holder.join();
            } catch (InterruptedException e) {
                return;
            }
            TreesLock.await();
            passed.set(1);
        }, "lock waiter");
        waiter.start();
        helper.runAfterDelay(40, () -> check(helper, passed.get() == 0, "the lock holds at first"));
        helper.succeedWhen(() -> check(helper, passed.get() == 1, "the lock opened"));
    }

    private static void check(GameTestHelper helper, boolean ok, String what) {
        if (!ok) {
            helper.fail(what);
        }
    }

    @GameTest(template = "empty")
    public static void overlapOfTilesIsCounted(GameTestHelper helper) {
        // tiles of 8 chunks that reach 2 further on each side: chunks 2 to 5 of a tile belong to it alone
        int[] tiles = {2, 2, 1, 1, 1, 1, 2, 2};
        for (int chunk = -16; chunk < 16; chunk++) {
            check(helper, SharedTerrain.tilesAt(chunk, 3, 2) == tiles[chunk & 7], "chunk " + chunk);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void onlyLowersNumbersInSettings(GameTestHelper helper) {
        check(helper, WeakPcProfile.set("a:1\nrenderDistance:20\nb:2\n", "renderDistance", "6").equals("a:1\nrenderDistance:6\nb:2\n"), "options.txt");
        check(helper, WeakPcProfile.set("renderDistance:4\n", "renderDistance", "6").equals("renderDistance:4\n"), "not raised");
        check(helper, WeakPcProfile.set("{\n  \"leaves_quality\": \"FANCY\",\n  \"x\": 1\n}", "leaves_quality", "\"FAST\"").equals("{\n  \"leaves_quality\": \"FAST\",\n  \"x\": 1\n}"), "json");
        check(helper, WeakPcProfile.set("\t#preset\n\tpreset = \"HIGH\"\n", "preset", "\"LOW\"").equals("\t#preset\n\tpreset = \"LOW\"\n"), "toml");
        check(helper, WeakPcProfile.set("a=1\r\n", "b", "2").equals("a=1\r\n"), "unknown key");
        helper.succeed();
    }
}
