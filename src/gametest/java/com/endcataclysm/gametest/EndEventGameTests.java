package com.endcataclysm.gametest;

import com.endcataclysm.EndCataclysm;
import com.endcataclysm.event.ActiveEndEvent;
import com.endcataclysm.event.EndEventManager;
import com.endcataclysm.event.EndEventType;
import com.endcataclysm.event.QuakeSeverity;
import com.endcataclysm.registry.ModParticles;
import com.endcataclysm.registry.ModSounds;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.TreeMap;

/** Run with {@code ./gradlew runGameTestServer}. Batches keep tests that share The End's event list apart. */
@GameTestHolder(EndCataclysm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EndEventGameTests {
    private static final int TICKS_PER_EVENT = 40;
    private static final int SETTLE_TICKS = 100;

    @GameTest(template = "empty")
    public static void everythingIsRegistered(GameTestHelper helper) {
        helper.assertTrue(ModSounds.SOUNDS.getEntries().size() == 13, "sound count");
        helper.assertTrue(ModParticles.PARTICLES.getEntries().size() == 8, "particle count");
        helper.assertTrue(ModSounds.SOUNDS.getEntries().stream().allMatch(sound -> sound.isPresent()), "sounds");
        helper.assertTrue(ModParticles.PARTICLES.getEntries().stream().allMatch(type -> type.isPresent()), "particles");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void otherDimensionsAreRejected(GameTestHelper helper) {
        for (ServerLevel level : helper.getLevel().getServer().getAllLevels()) {
            boolean accepted;
            try {
                EndEventManager.get(level);
                accepted = true;
            } catch (IllegalArgumentException expected) {
                accepted = false;
            }
            helper.assertTrue(accepted == (level.dimension() == Level.END), "wrong answer for " + level.dimension());
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "blocks", timeoutTicks = 600)
    public static void eventsNeverChangeBlocksOrEntities(GameTestHelper helper) {
        ServerLevel end = end(helper);
        EndEventManager manager = EndEventManager.get(end);
        // Entities (the End crystals) only load in ticketed chunks, and asynchronously: force the area and wait.
        forceArea(end, true);
        helper.runAtTickTime(SETTLE_TICKS, () -> {
            int[] blocks = blocks(end);
            Map<String, Integer> entities = entities(end);
            EndCataclysm.LOGGER.info("Baseline: {} blocks, entities {}", blocks.length, entities);
            helper.assertTrue(entities.containsKey("end_crystal"), "baseline has no entities to compare");
            EndEventType[] types = EndEventType.values();
            for (int i = 0; i < types.length; i++) {
                EndEventType type = types[i];
                helper.runAfterDelay(1 + i * TICKS_PER_EVENT, () -> {
                    manager.start(end, type, TICKS_PER_EVENT * 2, QuakeSeverity.SEVERE);
                    helper.assertTrue(manager.activeEvents().size() == 1, "events must not overlap by default");
                    helper.assertTrue(manager.activeEvents().get(0).type() == type, type.id() + " did not start");
                });
            }
            helper.runAfterDelay(1 + types.length * TICKS_PER_EVENT, () -> {
                manager.stop(end, null);
                forceArea(end, false);
                Map<String, Integer> changes = changes(blocks, blocks(end));
                helper.assertTrue(changes.isEmpty(), "blocks changed: " + changes);
                Map<String, Integer> now = entities(end);
                helper.assertTrue(now.equals(entities), "entities changed from " + entities + " to " + now);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "expiry", timeoutTicks = 100)
    public static void eventsEndByThemselves(GameTestHelper helper) {
        ServerLevel end = end(helper);
        EndEventManager.get(end).start(end, EndEventType.END_WIND, 20, QuakeSeverity.MINOR);
        helper.runAtTickTime(10, () -> helper.assertTrue(!EndEventManager.get(end).activeEvents().isEmpty(), "too early"));
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(EndEventManager.get(end).activeEvents().isEmpty(), "event did not end");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void eventsSurviveSaving(GameTestHelper helper) {
        ActiveEndEvent event = new ActiveEndEvent(EndEventType.END_QUAKE, 1234L, 600, -99L, 2);
        helper.assertTrue(event.equals(ActiveEndEvent.load(event.save())), "round trip");
        helper.assertTrue(ActiveEndEvent.load(new CompoundTag()) == null, "empty data must be ignored");
        helper.succeed();
    }

    private static ServerLevel end(GameTestHelper helper) {
        ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        helper.assertTrue(end != null, "no End dimension");
        return end;
    }

    private static void forceArea(ServerLevel end, boolean forced) {
        for (int chunkX = -4; chunkX <= 4; chunkX++) {
            for (int chunkZ = -4; chunkZ <= 4; chunkZ++) {
                end.setChunkForced(chunkX, chunkZ, forced);
            }
        }
    }

    private static Map<String, Integer> entities(ServerLevel end) {
        Map<String, Integer> counts = new TreeMap<>();
        for (Entity entity : end.getAllEntities()) {
            counts.merge(entity.getType().toShortString(), 1, Integer::sum);
        }
        return counts;
    }

    /** Every block state in a 9x9 chunk area on the main island. */
    private static int[] blocks(ServerLevel end) {
        int[] states = new int[81 * end.getSectionsCount() * 4096];
        int index = 0;
        for (int chunkX = -4; chunkX <= 4; chunkX++) {
            for (int chunkZ = -4; chunkZ <= 4; chunkZ++) {
                for (LevelChunkSection section : end.getChunk(chunkX, chunkZ).getSections()) {
                    for (int i = 0; i < 4096; i++) {
                        states[index++] = Block.getId(section.getBlockState(i & 15, i >> 8, i >> 4 & 15));
                    }
                }
            }
        }
        return states;
    }

    /** Vanilla End crystals keep relighting the fire beneath them, which ages all by itself. */
    private static boolean isFire(int state) {
        return Block.stateById(state).is(Blocks.FIRE);
    }

    /** Human-readable list of changes, empty if there are none. */
    private static Map<String, Integer> changes(int[] before, int[] after) {
        Map<String, Integer> changes = new TreeMap<>();
        for (int i = 0; i < before.length; i++) {
            if (before[i] != after[i] && !isFire(before[i]) && !isFire(after[i])) {
                changes.merge(Block.stateById(before[i]) + " -> " + Block.stateById(after[i]), 1, Integer::sum);
            }
        }
        return changes;
    }
}
