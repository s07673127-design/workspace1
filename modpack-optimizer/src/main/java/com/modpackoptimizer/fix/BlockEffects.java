package com.modpackoptimizer.fix;

import einstein.subtle_effects.util.BlockTickerProvider;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Subtle Effects asks about 30 questions (is it a campfire, is it in this list of the settings, ...) for each of about
 * 1300 random blocks a tick. The answers only depend on the kind of block, so each kind is asked once a second.
 */
public final class BlockEffects {
    private static final long KEEP_NANOS = 1_000_000_000L;

    /** Takes the place of the mod's map from question to effect. */
    public static final class Special extends HashMap<Predicate<BlockState>, BlockTickerProvider> {
        private final transient Map<BlockState, List<BlockTickerProvider>> known = new IdentityHashMap<>();
        private transient List<BlockTickerProvider> found = List.of();
        private transient long since;

        public Special(Map<Predicate<BlockState>, BlockTickerProvider> old) {
            super(old);
        }

        /** The mod's only use: test the question with a block, then apply the effect. It gets one pair for all. */
        @Override
        public void forEach(BiConsumer<? super Predicate<BlockState>, ? super BlockTickerProvider> action) {
            Predicate<BlockState> any = state -> {
                found = effects(state);
                return !found.isEmpty();
            };
            BlockTickerProvider all = (state, level, pos, random) -> {
                for (BlockTickerProvider effect : found) {
                    effect.apply(state, level, pos, random);
                }
            };
            action.accept(any, all);
        }

        List<BlockTickerProvider> effects(BlockState state) {
            long now = System.nanoTime();
            if (now - since > KEEP_NANOS) {
                known.clear();
                since = now;
            }
            List<BlockTickerProvider> effects = known.get(state);
            if (effects == null) {
                List<BlockTickerProvider> matching = new ArrayList<>();
                super.forEach((question, effect) -> {
                    if (question.test(state)) {
                        matching.add(effect);
                    }
                });
                effects = List.copyOf(matching);
                known.put(state, effects);
            }
            return effects;
        }
    }

    // ---- geysers ---------------------------------------------------------------------------------------------------

    private static final Map<Block, Boolean> GEYSER_GROUND = new IdentityHashMap<>();
    private static long geysersSince;
    private static List<Supplier<?>> geyserLists;

    /** Whether a geyser of any type may stand on this block or its fluid; true when that cannot be read. */
    public static boolean geyserGround(BlockState state) {
        long now = System.nanoTime();
        if (now - geysersSince > KEEP_NANOS) {
            GEYSER_GROUND.clear();
            geysersSince = now;
        }
        return ground(state.getBlock()) || !state.getFluidState().isEmpty()
                && ground(state.getFluidState().createLegacyBlock().getBlock());
    }

    private static boolean ground(Block block) {
        Boolean known = GEYSER_GROUND.get(block);
        if (known == null) {
            known = false;
            for (Supplier<?> list : lists()) {
                known |= !(list.get() instanceof List<?> blocks) || blocks.contains(block);
            }
            GEYSER_GROUND.put(block, known);
        }
        return known;
    }

    private static List<Supplier<?>> lists() {
        if (geyserLists == null) {
            List<Supplier<?>> lists = new ArrayList<>();
            try {
                Class<?> type = Class.forName("einstein.subtle_effects.ticking.tickers.geyser.GeyserType");
                Field blocks = type.getField("spawnableBlocks");
                for (Object geyser : type.getEnumConstants()) {
                    lists.add((Supplier<?>) blocks.get(geyser));
                }
            } catch (ReflectiveOperationException | ClassCastException e) {
                com.modpackoptimizer.ModpackOptimizer.LOG.warn("Cannot read the geysers of Subtle Effects; they run as without this mod", e);
                lists = List.of(() -> null);
            }
            geyserLists = lists;
        }
        return geyserLists;
    }

    private BlockEffects() {}
}
