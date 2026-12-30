package com.modpackoptimizer.fix;

import net.minecraft.world.level.block.state.BlockState;

/**
 * What one rule ("is it sand?", "is it in this tag?") said about the block states it has seen. Entries are immutable,
 * so threads may share the table: at worst an answer is worked out twice.
 */
public final class StateAnswers {
    private static final int SIZE = 32;
    /** Tags may change with /reload; answers of an older age do not count. */
    private static volatile int age;

    public record Answer(BlockState state, boolean value, int age) {}

    private final Answer[] answers = new Answer[SIZE];

    public static void forgetAll() {
        age++;
    }

    public Answer find(BlockState state) {
        Answer answer = answers[slot(state)];
        return answer != null && answer.state == state && answer.age == age ? answer : null;
    }

    /** @param startedAt the age read before the rule was asked */
    public void put(BlockState state, boolean value, int startedAt) {
        answers[slot(state)] = new Answer(state, value, startedAt);
    }

    public static int age() {
        return age;
    }

    private static int slot(BlockState state) {
        int hash = System.identityHashCode(state);
        return (hash ^ hash >>> 8) & SIZE - 1;
    }
}
