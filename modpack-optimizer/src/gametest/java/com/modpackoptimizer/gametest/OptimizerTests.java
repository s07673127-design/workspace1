package com.modpackoptimizer.gametest;

import com.modpackoptimizer.ModpackOptimizer;
import com.modpackoptimizer.fix.AirScan;
import com.modpackoptimizer.fix.BiomeCentres;
import com.modpackoptimizer.fix.PlayerChecks;
import com.modpackoptimizer.WeakPcProfile;
import com.modpackoptimizer.fix.SharedTerrain;
import com.modpackoptimizer.fix.SpareMemory;
import com.modpackoptimizer.fix.StateAnswers;
import com.modpackoptimizer.fix.StateCache;
import com.modpackoptimizer.fix.ThreadOrder;
import com.modpackoptimizer.fix.UsedLast;
import com.modpackoptimizer.fix.TreesLock;
import com.mojang.brigadier.StringReader;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.commands.arguments.selector.EntitySelectorParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ModpackOptimizer.ID)
@PrefixGameTestTemplate(false)
public final class OptimizerTests {
    /** "Do not load it" must not wait for land that is being made; asking properly still gives the land. */
    @GameTest(template = "empty")
    public static void unfinishedLandIsNotWaitedFor(GameTestHelper helper) {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        var chunks = level.getChunkSource();
        var full = net.minecraft.world.level.chunk.ChunkStatus.FULL;
        chunks.addRegionTicket(net.minecraft.server.level.TicketType.PORTAL, new net.minecraft.world.level.ChunkPos(4100, 4100), 3, new BlockPos(65600, 64, 65600));
        // Takes up the ticket: from here on the land is being made.
        chunks.save(false);
        helper.assertTrue(chunks.getChunk(4100, 4100, full, false) == null, "waited for the land");
        helper.assertTrue(chunks.getChunk(4100, 4100, full, true) != null, "no land");
        helper.assertTrue(chunks.getChunk(4100, 4100, full, false) != null, "finished land is not given");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stepsIntoUnfinishedLandAreHeld(GameTestHelper helper) {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        level.getChunk(4200, 4200);
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        player.setPos(4200 * 16 + 15.5, 80, 4200 * 16 + 8);
        double z = player.getZ();
        helper.assertTrue(com.modpackoptimizer.fix.EdgeOfLand.unfinished(player, 4201 * 16 + 0.3, z), "a step over the edge");
        helper.assertTrue(!com.modpackoptimizer.fix.EdgeOfLand.unfinished(player, 4200 * 16 + 8, z), "a step on finished land");
        helper.assertTrue(!com.modpackoptimizer.fix.EdgeOfLand.unfinished(player, 4300 * 16, z), "sent far away");
        level.getChunk(4201, 4200);
        helper.assertTrue(!com.modpackoptimizer.fix.EdgeOfLand.unfinished(player, 4201 * 16 + 0.3, z), "the land is there now");
        helper.succeed();
    }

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
    public static void climateOfPlacesIsRemembered(GameTestHelper helper) {
        BiomeCentres centres = new BiomeCentres();
        check(helper, !centres.find(0.0F, 0.0F), "nothing is known at first");
        centres.keep(3.0F);
        check(helper, centres.find(0.0F, 0.0F) && centres.found() == 3.0F, "a kept value is found");
        for (int i = 1; i <= 1000; i++) { // far more places than there is room for
            float x = i * 0.37F;
            check(helper, !centres.find(x, -x), "another place is not known: " + i);
            centres.keep(i);
            check(helper, centres.find(x, -x) && centres.found() == i, "the last place is known: " + i);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void javaGivesSpareMemoryBack(GameTestHelper helper) {
        check(helper, SpareMemory.giveBack(30), "Java takes the setting");
        var options = java.lang.management.ManagementFactory.getPlatformMXBean(com.sun.management.HotSpotDiagnosticMXBean.class);
        check(helper, options.getVMOption("MaxHeapFreeRatio").getValue().equals("30"), "at most 30 % stay empty");
        check(helper, Integer.parseInt(options.getVMOption("MinHeapFreeRatio").getValue()) <= 25, "a little less at least");
        helper.succeed();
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
        check(helper, WeakPcProfile.farther("a:1\nrenderDistance:6\nsimulationDistance:5\n").equals("a:1\nrenderDistance:8\nsimulationDistance:4\n"), "farther");
        check(helper, WeakPcProfile.farther("renderDistance:10\nsimulationDistance:5\n").equals("renderDistance:10\nsimulationDistance:5\n"), "own distance kept");
        check(helper, WeakPcProfile.set("{\n  \"leaves_quality\": \"FANCY\",\n  \"x\": 1\n}", "leaves_quality", "\"FAST\"").equals("{\n  \"leaves_quality\": \"FAST\",\n  \"x\": 1\n}"), "json");
        check(helper, WeakPcProfile.set("\t#preset\n\tpreset = \"HIGH\"\n", "preset", "\"LOW\"").equals("\t#preset\n\tpreset = \"LOW\"\n"), "toml");
        check(helper, WeakPcProfile.set("a=1\r\n", "b", "2").equals("a=1\r\n"), "unknown key");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void selectorsAnswerAsBefore(GameTestHelper helper) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        check(helper, java.util.Arrays.stream(net.minecraft.commands.arguments.selector.options.EntitySelectorOptions.class.getDeclaredMethods())
                .anyMatch(m -> m.getName().contains("lookFirst")), "the fix is in the game");
        Villager villager = helper.spawn(EntityType.VILLAGER, new BlockPos(1, 2, 1));
        villager.hurtTime = 1;
        ItemStack marked = new ItemStack(Items.SNOWBALL);
        marked.getOrCreateTag().putBoolean("drop_blood", true);
        marked.getOrCreateTag().putInt("CustomModelData", 7);
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        ItemEntity item = new ItemEntity(helper.getLevel(), at.getX(), at.getY(), at.getZ(), marked);
        ItemEntity plain = new ItemEntity(helper.getLevel(), at.getX(), at.getY(), at.getZ(), new ItemStack(Items.STICK));
        String[] questions = {"{HurtTime:1s}", "{HurtTime:0s}", "{HurtTime:1}", "{HurtTime:1s,VillagerData:{profession:\"minecraft:none\"}}",
                "{HurtTime:1s,VillagerData:{profession:\"minecraft:mason\"}}", "{HurtTime:0s,Health:20.0f}", "{Health:20.0f}", "{}",
                "{Item:{tag:{drop_blood:true}}}", "{Item:{tag:{drop_blood:false}}}", "{Item:{tag:{}}}", "{Item:{id:\"minecraft:stick\"}}",
                "{Item:{id:\"minecraft:stick\",tag:{drop_blood:true}}}", "{Item:{tag:{drop_blood:true,CustomModelData:7}},PickupDelay:0s}"};
        int yes = 0;
        for (Entity entity : new Entity[]{villager, item, plain}) {
            for (String question : questions) {
                boolean fits = NbtUtils.compareNbt(TagParser.parseTag(question), entity.saveWithoutId(new CompoundTag()), true);
                yes += fits ? 1 : 0;
                for (String not : new String[]{"", "!"}) {
                    var selector = new EntitySelectorParser(new StringReader("@s[nbt=" + not + question + "]"), true).parse();
                    boolean found = !selector.findEntities(entity.createCommandSourceStack().withPermission(4)).isEmpty();
                    check(helper, found == (fits == not.isEmpty()), entity.getType() + " " + not + question);
                }
            }
        }
        check(helper, yes == 4 + 4 + 2, "fitting questions: " + yes);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void scanFindsEveryBlock(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.getLevel().setBlockAndUpdate(at, Blocks.SOUL_SAND.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(at.offset(0, 40, 0), Blocks.SOUL_SAND.defaultBlockState());
        LevelChunk chunk = helper.getLevel().getChunkAt(at);
        for (Block wanted : new Block[]{Blocks.SOUL_SAND, Blocks.BEDROCK, Blocks.GRASS_BLOCK, Blocks.AIR, Blocks.CAKE}) {
            Map<BlockPos, String> expected = new HashMap<>();
            for (BlockPos pos : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), chunk.getMinBuildHeight(), chunk.getPos().getMinBlockZ(),
                    chunk.getPos().getMaxBlockX(), chunk.getMaxBuildHeight() - 1, chunk.getPos().getMaxBlockZ())) {
                if (chunk.getBlockState(pos).is(wanted) && pos.getY() < chunk.getLevel().getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ())
                        && !(wanted == Blocks.AIR && chunk.getSection(chunk.getSectionIndex(pos.getY())).hasOnlyAir())) {
                    expected.put(pos.immutable(), "x");
                }
            }
            Map<BlockPos, String> found = new HashMap<>();
            AirScan.collect(chunk, found, state -> state.is(wanted) ? "x" : null);
            check(helper, found.equals(expected), wanted + ": " + found.size() + " of " + expected.size());
            check(helper, wanted != Blocks.SOUL_SAND || found.size() >= 2, "soul sand is there");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void pictureGoesFirst(GameTestHelper helper) {
        check(helper, ThreadOrder.wanted("Render thread", 5) == 7 && ThreadOrder.wanted("Render thread", 10) == 10, "picture");
        check(helper, ThreadOrder.wanted("streamsreflowing-sampler", 5) == 2 && ThreadOrder.wanted("HYW-map-io", 1) == 1, "maps");
        check(helper, ThreadOrder.wanted("Worker-Main-3", 5) == 4 && ThreadOrder.wanted("Server thread", 8) == 8 && ThreadOrder.wanted("Server thread", 5) == 7 && ThreadOrder.wanted("C2ME worker #2", 5) == 4, "others");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tileOfLongAgoGoesFirst(GameTestHelper helper) {
        UsedLast<String> tiles = new UsedLast<>(3);
        for (long key = 1; key <= 3; key++) {
            tiles.computeIfAbsent(key, k -> "tile " + k);
        }
        check(helper, "tile 1".equals(tiles.get(1)), "kept");
        tiles.computeIfAbsent(4, k -> "tile " + k);
        check(helper, tiles.get(2) == null && tiles.get(1) != null && tiles.get(3) != null && tiles.size() == 3, "the one used longest ago goes");
        check(helper, "tile 4".equals(tiles.computeIfAbsent(4, k -> "again")), "not made twice");
        check(helper, tiles.removeIf("tile 1"::equals) == 1 && tiles.size() == 2, "expired");
        check(helper, UsedLast.limit(0, 6L << 30) == 48 && UsedLast.limit(0, 4L << 30) == 32 && UsedLast.limit(0, 2L << 30) == 32
                && UsedLast.limit(0, 32L << 30) == 256 && UsedLast.limit(90, 1) == 90, "limit");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void worldGetsSmallerWhileTheChipIsBehind(GameTestHelper helper) {
        var judge = new com.modpackoptimizer.fix.GraphicsLoad.Judge(75);
        long ms = 1_000_000L;
        for (int i = 0; i < 3; i++) {
            check(helper, !judge.look(200 * ms), "one slow moment is no reason");
        }
        check(helper, !judge.look(100 * ms) && !judge.look(200 * ms), "counts anew after a good moment");
        for (int i = 0; i < 3; i++) {
            judge.look(200 * ms);
        }
        check(helper, judge.percent() == 65, "smaller when it stays slow");
        check(helper, judge.look(900 * ms) && judge.percent() == 45, "at once in danger");
        check(helper, !judge.look(900 * ms) && judge.percent() == 45, "not below the least");
        for (int i = 0; i < 400; i++) {
            judge.look(5 * ms);
        }
        check(helper, judge.percent() == 75, "back to what was chosen, not above");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void worldIsAsSharpAsTheTimeForAPictureAllows(GameTestHelper helper) {
        var pace = new com.modpackoptimizer.fix.GraphicsLoad.Pace(100, 55);
        long time = 16_666_667L;
        // A chip that takes 8 ms for everything that does not depend on the pixels, and 16 ms for all of them.
        for (int i = 0; i < 400; i++) {
            pace.look(chip(pace.percent(), 8, 16), 9_000_000L, time);
        }
        check(helper, chip(pace.percent(), 8, 16) <= time && pace.percent() >= 65, "60 pictures a second at " + pace.percent());
        int settled = pace.percent();
        for (int i = 0; i < 400; i++) {
            check(helper, !pace.look(chip(settled, 8, 16), 9_000_000L, time), "does not go to and fro");
        }
        for (int i = 0; i < 400; i++) {
            pace.look(40_000_000L, 500_000L, time);
        }
        check(helper, pace.percent() == 100, "a slow processor is no reason for blur");
        for (int i = 0; i < 7; i++) {
            check(helper, !pace.look(90_000_000L, 50_000_000L, time), "a few slow pictures are no reason");
        }
        for (int i = 0; i < 400; i++) {
            pace.look(90_000_000L, 50_000_000L, time);
        }
        check(helper, pace.percent() == 55, "not below the least");
        for (int i = 0; i < 800; i++) {
            pace.look(3_000_000L, 1_000_000L, time);
        }
        check(helper, pace.percent() == 100, "sharp again");
        helper.succeed();
    }

    private static long chip(int percent, double always, double pixels) {
        return (long) ((always + pixels * percent * percent / 10_000) * 1_000_000);
    }

    /** A jar inside a jar reads the same from its file, also for several at once and after an interrupted thread. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void jarInsideAJarIsReadFromAFile(GameTestHelper helper) throws Exception {
        java.nio.file.Path folder = java.nio.file.Files.createTempDirectory("nested");
        byte[][] content = new byte[40][];
        var random = new java.util.Random(5);
        var inner = new java.io.ByteArrayOutputStream();
        try (var zip = new java.util.zip.ZipOutputStream(inner)) {
            for (int i = 0; i < content.length; i++) {
                content[i] = new byte[3000 + i * 500];
                random.nextBytes(content[i]);
                zip.putNextEntry(new java.util.zip.ZipEntry("a/" + i + ".bin"));
                zip.write(content[i]);
            }
        }
        java.nio.file.Path outer = folder.resolve("outer.jar");
        try (var zip = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(outer))) {
            zip.putNextEntry(new java.util.zip.ZipEntry("in.jar"));
            zip.write(inner.toByteArray());
        }
        try (var first = java.nio.file.FileSystems.newFileSystem(outer); var second = java.nio.file.FileSystems.newFileSystem(first.getPath("in.jar"))) {
            java.nio.file.Path files = folder.resolve("cache");
            check(helper, com.modpackoptimizer.fix.NestedJars.move(second, files) >= inner.size(), "moved");
            check(helper, com.modpackoptimizer.fix.NestedJars.move(second, files.resolveSibling("other")) == 0, "only once");
            Thread hurried = new Thread(() -> {
                Thread.currentThread().interrupt();
                try {
                    java.nio.file.Files.readAllBytes(second.getPath("a/3.bin"));
                } catch (java.io.IOException e) {
                    // its own problem
                }
            });
            hurried.start();
            hurried.join();
            boolean same = java.util.stream.IntStream.range(0, 400).parallel().allMatch(i -> {
                try {
                    return java.util.Arrays.equals(content[i % 40], java.nio.file.Files.readAllBytes(second.getPath("a/" + i % 40 + ".bin")));
                } catch (java.io.IOException e) {
                    return false;
                }
            });
            check(helper, same, "the same content");
        }
        helper.succeed();
    }
}
