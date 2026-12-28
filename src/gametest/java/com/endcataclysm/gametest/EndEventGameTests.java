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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Run with {@code ./gradlew runGameTestServer}. Batches keep tests that share The End's event list apart. */
@GameTestHolder(EndCataclysm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EndEventGameTests {
    private static final int TICKS_PER_EVENT = 40;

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
        long before = hash(end);
        int entities = countEntities(end);
        EndEventType[] types = EndEventType.values();
        for (int i = 0; i < types.length; i++) {
            EndEventType type = types[i];
            helper.runAtTickTime(1 + i * TICKS_PER_EVENT, () -> {
                manager.start(end, type, TICKS_PER_EVENT * 2, QuakeSeverity.SEVERE);
                helper.assertTrue(manager.activeEvents().size() == 1, "events must not overlap by default");
                helper.assertTrue(manager.activeEvents().get(0).type() == type, type.id() + " did not start");
            });
        }
        helper.runAtTickTime(1 + types.length * TICKS_PER_EVENT, () -> {
            manager.stop(end, null);
            helper.assertTrue(hash(end) == before, "an event changed blocks");
            helper.assertTrue(countEntities(end) == entities, "an event changed entities");
            helper.succeed();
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

    private static int countEntities(ServerLevel end) {
        int count = 0;
        for (var ignored : end.getAllEntities()) {
            count++;
        }
        return count;
    }

    /** Hash of every block state in a 9x9 chunk area on the main island. */
    private static long hash(ServerLevel end) {
        long hash = 7;
        for (int chunkX = -4; chunkX <= 4; chunkX++) {
            for (int chunkZ = -4; chunkZ <= 4; chunkZ++) {
                LevelChunk chunk = end.getChunk(chunkX, chunkZ);
                for (LevelChunkSection section : chunk.getSections()) {
                    if (section.hasOnlyAir()) {
                        hash = hash * 31;
                        continue;
                    }
                    for (int i = 0; i < 4096; i++) {
                        hash = hash * 31 + Block.getId(section.getBlockState(i & 15, i >> 8, i >> 4 & 15));
                    }
                }
            }
        }
        return hash;
    }
}
