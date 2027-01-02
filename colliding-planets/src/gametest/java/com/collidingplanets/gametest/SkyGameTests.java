package com.collidingplanets.gametest;

import com.collidingplanets.CollidingPlanets;
import com.collidingplanets.config.CommonConfig;
import com.collidingplanets.event.ActiveEvent;
import com.collidingplanets.event.CosmicEvent;
import com.collidingplanets.event.EventPicker;
import com.collidingplanets.event.Rarity;
import com.collidingplanets.server.SkyData;
import com.collidingplanets.sky.Countdown;
import com.collidingplanets.sky.FinaleTimeline;
import com.collidingplanets.sky.PlanetPath;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Checks of the clock, the events and the promise that nothing in the world is touched. */
@GameTestHolder(CollidingPlanets.ID)
@PrefixGameTestTemplate(false)
public final class SkyGameTests {
    private static final String EMPTY = "empty";

    private static void command(GameTestHelper helper, String command) {
        MinecraftServer server = helper.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    /** A clock of its own, so that the simulated days do not disturb the server. */
    private static final class Clock {
        private final SkyData data = new SkyData();
        private final Method tick;

        private Clock() {
            try {
                tick = SkyData.class.getDeclaredMethod("tick", long.class, RandomSource.class);
                tick.setAccessible(true);
            } catch (NoSuchMethodException e) {
                throw new IllegalStateException(e);
            }
        }

        private void tick(long dayTime, RandomSource random) {
            try {
                tick.invoke(data, dayTime, random);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    @GameTest(template = EMPTY, batch = "countdown")
    public static void countdownTakesExactlyAHundredDays(GameTestHelper helper) {
        Clock clock = new Clock();
        RandomSource random = RandomSource.create(1L);
        long time = 24000L * 7 + 5;
        clock.tick(time, random);
        check(Countdown.day(clock.data.elapsed()) == 1, "An existing world must begin with day 1");
        long end = time - 5 + 99L * 24000L + 13000L;
        while (time < end - 1) {
            clock.tick(++time, random);
            check(!clock.data.isFinaleRunning(), "The collision came too early, at " + clock.data.elapsed());
        }
        check(Countdown.day(clock.data.elapsed()) == 100, "Day 100 was expected");
        clock.tick(++time, random);
        clock.tick(++time, random);
        check(clock.data.isFinaleRunning(), "The collision must begin at dusk of day 100");
        for (int i = 0; i < 4900; i++) {
            clock.tick(++time, random);
        }
        check(clock.data.isOver(), "The collision must end and leave the remnant");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = "clock")
    public static void sleepingSkipsAheadAndTheClockNeverRunsBack(GameTestHelper helper) {
        check(Countdown.advance(13000, 24000) == 11000, "Sleeping");
        check(Countdown.advance(50000, 1000) == 23000, "time set day counts as the next morning");
        Clock clock = new Clock();
        RandomSource random = RandomSource.create(2L);
        clock.tick(18000, random);
        clock.tick(24000, random);
        check(Countdown.day(clock.data.elapsed()) == 2, "After the first slept night it is day 2");
        clock.tick(1000, random);
        check(Countdown.day(clock.data.elapsed()) == 3 || clock.data.elapsed() == 25000, "Unexpected " + clock.data.elapsed());
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = "path")
    public static void planetsGrowApproachAndTouchOnlyAtTheEnd(GameTestHelper helper) {
        PlanetPath.Pair before = PlanetPath.at(1.0);
        check(Math.toDegrees(before.radiusA()) < 0.2, "Tiny dots on day 1");
        check(Math.toDegrees(before.a().angle(before.b())) > 70, "Visible in different directions");
        for (double day = 1.1; day <= 100.6; day += 0.1) {
            PlanetPath.Pair now = PlanetPath.at(day);
            check(now.radiusA() >= before.radiusA() && now.radiusB() >= before.radiusB(), "Shrinks on day " + day);
            check(now.gap() <= before.gap() + 1.0E-9, "Moves away on day " + day);
            check(now.gap() > 0.0, "Touches already on day " + day);
            before = now;
        }
        double gap = PlanetPath.during(0.0).gap();
        check(Math.abs(gap - PlanetPath.at(Countdown.exactDay(Countdown.FINALE_AT)).gap()) < 1.0E-6, "The finale jumps at its beginning");
        check(gap > 0.01, "There must be room to move together: " + gap);
        check(PlanetPath.during(FinaleTimeline.CONTACT - 0.05).gap() > 0.0, "Contact too early");
        check(PlanetPath.during(FinaleTimeline.CONTACT + 0.05).gap() < 0.0, "No contact");
        check(FinaleTimeline.remnant(1.0) == 1.0 && FinaleTimeline.dissolve(1.0) == 1.0, "Only the remnant may stay");
        helper.succeed();
    }

    /** Runs the whole countdown fifteen times and looks at what happened. */
    @GameTest(template = EMPTY, batch = "events")
    public static void eventsAreVariedRareOnesAreRareAndRulesHold(GameTestHelper helper) {
        Map<Rarity, Integer> count = new EnumMap<>(Rarity.class);
        Map<CosmicEvent, Integer> each = new EnumMap<>(CosmicEvent.class);
        int total = 0;
        for (int run = 0; run < 15; run++) {
            Clock clock = new Clock();
            RandomSource random = RandomSource.create(100L + run);
            List<ActiveEvent> before = List.of();
            CosmicEvent last = null;
            for (long time = 0; time < 99L * 24000L; time++) {
                clock.tick(time, random);
                List<ActiveEvent> now = clock.data.active();
                if (now.size() > before.size() || !now.isEmpty() && now.get(now.size() - 1).age() == 0) {
                    ActiveEvent started = now.get(now.size() - 1);
                    if (started.age() == 0) {
                        total++;
                        count.merge(started.event().rarity(), 1, Integer::sum);
                        each.merge(started.event(), 1, Integer::sum);
                        check(started.event() != last, "Twice in a row: " + last);
                        check(Countdown.exactDay(time) >= started.event().unlockDay(), started.event() + " is not unlocked on day " + Countdown.day(time));
                        check(started.event().when().fits(time % 24000), started.event() + " at " + time % 24000);
                        for (ActiveEvent a : now) {
                            check(a == started || a.event().goesWith(started.event()) || a.duration() - a.age() <= a.fade(), a.event() + " with " + started.event());
                        }
                        last = started.event();
                    }
                }
                check(now.stream().filter(a -> a.event() != CosmicEvent.CLOSE_MOON && a.duration() - a.age() > a.fade()).count() <= 2, "Too many at once");
                before = now;
            }
        }
        CollidingPlanets.LOGGER.info("EVENTS in 15 countdowns: {} {} {}", total, count, each);
        check(total > 15 * 60 && total < 15 * 200, "Number of events: " + total);
        check(each.size() == CosmicEvent.values().length, "Never seen: " + (CosmicEvent.values().length - each.size()) + " events, " + each);
        check(count.get(Rarity.COMMON) > 2 * count.get(Rarity.UNCOMMON), "Common events must be the most frequent");
        check(count.get(Rarity.UNCOMMON) > 2 * count.get(Rarity.RARE), "Rare events must be rarer than uncommon ones");
        // The great events stayed as frequent when all others became rarer, so they are not compared here.
        int great = each.entrySet().stream().filter(e -> e.getKey().isGrand()).mapToInt(Map.Entry::getValue).sum();
        check(count.get(Rarity.RARE) > count.get(Rarity.EXTREMELY_RARE) - great, "The rarest events must be the rarest");
        check(EventPicker.weight(CosmicEvent.COSMIC_SUPERSTORM, 98L * 24000L) > 2 * EventPicker.weight(CosmicEvent.COSMIC_SUPERSTORM, 45L * 24000L),
                "Some events must become more likely");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = "moon")
    public static void closeMoonStaysFiveDays(GameTestHelper helper) {
        Clock clock = new Clock();
        RandomSource random = RandomSource.create(3L);
        clock.tick(0, random);
        try {
            Method start = SkyData.class.getDeclaredMethod("start", ActiveEvent.class);
            start.setAccessible(true);
            start.invoke(clock.data, EventPicker.create(CosmicEvent.CLOSE_MOON, random));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        // Every night is slept through.
        long time = 0;
        for (int day = 0; day < 5; day++) {
            check(clock.data.active().stream().anyMatch(a -> a.event() == CosmicEvent.CLOSE_MOON), "Gone on day " + day);
            for (int i = 0; i < 12999; i++) {
                clock.tick(++time, random);
            }
            time = (day + 1) * 24000L - 1;
            clock.tick(time, random);
        }
        clock.tick(++time, random);
        clock.tick(++time, random);
        check(clock.data.active().stream().noneMatch(a -> a.event() == CosmicEvent.CLOSE_MOON), "Still there after five days");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = "saving")
    public static void everythingIsSavedWithTheWorld(GameTestHelper helper) {
        Clock clock = new Clock();
        RandomSource random = RandomSource.create(4L);
        for (long time = 0; time < 24000L * 12; time++) {
            clock.tick(time, random);
        }
        CompoundTag saved = clock.data.save(new CompoundTag());
        try {
            Method load = SkyData.class.getDeclaredMethod("load", CompoundTag.class);
            load.setAccessible(true);
            SkyData loaded = (SkyData) load.invoke(null, saved);
            check(loaded.state(true).equals(clock.data.state(true)), "The loaded sky differs");
            check(loaded.save(new CompoundTag()).equals(saved), "The second save differs");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        helper.succeed();
    }

    /** The whole collision and every event run on the real server above blocks, animals and a chest. */
    @GameTest(template = EMPTY, batch = "world", timeoutTicks = 2400)
    public static void nothingInTheWorldIsTouched(GameTestHelper helper) {
        Level level = helper.getLevel();
        BlockPos o = helper.absolutePos(BlockPos.ZERO);
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.GLASS);
        helper.setBlock(new BlockPos(2, 1, 1), Blocks.CHEST);
        helper.setBlock(new BlockPos(3, 1, 1), Blocks.OAK_LEAVES);
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(2, 2, 2));
        cow.setInvulnerable(false);
        float health = cow.getHealth();
        List<BlockState> blocks = new ArrayList<>();
        BlockPos.betweenClosed(o.offset(-12, -4, -12), o.offset(16, 12, 16)).forEach(p -> blocks.add(level.getBlockState(p)));
        int[] light = new int[2];
        helper.runAtTickTime(40, () -> {
            // Noon, far from sunrise and sunset: the test world goes on with the time of the last run. And not at once, because the light of
            // the blocks is worked out on another thread.
            helper.getLevel().setDayTime(6000);
            level.updateSkyBrightness();
            light[0] = level.getSkyDarken();
            light[1] = level.getMaxLocalRawBrightness(o.offset(1, 3, 1));
            // One minute instead of four.
            CommonConfig.FINALE_SECONDS.set(60);
            command(helper, "planets finale");
            CommonConfig.FINALE_SECONDS.set(240);
        });
        CosmicEvent[] all = CosmicEvent.values();
        for (int i = 0; i < all.length; i++) {
            CosmicEvent e = all[i];
            helper.runAtTickTime(1300 + i * 36L, () -> {
                command(helper, "planets event start " + e.id() + " 30");
                check(SkyData.get(level.getServer()).active().stream().anyMatch(a -> a.event() == e), e + " did not start");
            });
        }
        helper.runAtTickTime(50, () -> check(SkyData.get(level.getServer()).isFinaleRunning(), "The collision did not start"));
        helper.runAtTickTime(2350, () -> {
            check(SkyData.get(level.getServer()).isOver(), "The collision did not end");
            int[] i = {0};
            BlockPos.betweenClosed(o.offset(-12, -4, -12), o.offset(16, 12, 16)).forEach(p ->
                    check(blocks.get(i[0]++) == level.getBlockState(p), "Block changed at " + p.toShortString()));
            check(cow.isAlive() && cow.getHealth() == health, "The cow was hurt");
            check(level.getSkyDarken() == light[0] && level.getMaxLocalRawBrightness(o.offset(1, 3, 1)) == light[1], "Real light changed: " + level.getSkyDarken() + " instead of " + light[0] + ", " + level.getMaxLocalRawBrightness(o.offset(1, 3, 1)) + " instead of " + light[1]
                            + ", rain " + level.getRainLevel(1.0F) + ", time " + level.getDayTime());
            command(helper, "planets event stop all");
            command(helper, "planets day 1");
            check(Countdown.day(SkyData.get(level.getServer()).elapsed()) == 1 && !SkyData.get(level.getServer()).isOver(), "The countdown did not restart");
            helper.succeed();
        });
    }

    /** Small and great events in whole countdowns. */
    private static int[] count(double rarer, int runs) {
        double before = CommonConfig.SMALL_EVENTS_RARER.get();
        CommonConfig.SMALL_EVENTS_RARER.set(rarer);
        int[] count = new int[2];
        for (int run = 0; run < runs; run++) {
            Clock clock = new Clock();
            RandomSource random = RandomSource.create(100L + run);
            List<CosmicEvent> last = List.of();
            for (long time = 0; time < 24000L * 99; time++) {
                clock.tick(time, random);
                List<CosmicEvent> now = clock.data.active().stream().map(ActiveEvent::event).toList();
                for (CosmicEvent e : now) {
                    if (!last.contains(e)) {
                        count[e.isGrand() ? 1 : 0]++;
                    }
                }
                last = now;
            }
        }
        CommonConfig.SMALL_EVENTS_RARER.set(before);
        return count;
    }

    @GameTest(template = EMPTY, batch = "rarer")
    public static void smallEventsAreThreeTimesRarer(GameTestHelper helper) {
        check(CommonConfig.SMALL_EVENTS_RARER.get() == 3.0, "The default is 3");
        int[] before = count(1.0, 40);
        int[] now = count(3.0, 40);
        String text = "small " + before[0] + " -> " + now[0] + ", great " + before[1] + " -> " + now[1];
        CollidingPlanets.LOGGER.info("Events in 40 countdowns: {}", text);
        double ratio = before[0] / (double) now[0];
        check(ratio > 2.7 && ratio < 3.3, text);
        check(now[1] > before[1] * 0.75 && now[1] < before[1] * 1.35, text);
        helper.succeed();
    }
}
