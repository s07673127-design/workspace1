package com.civilizations.quest;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** One thing to do for a quest. Most objectives count events, see {@link QuestService#advance}. */
public abstract class QuestObjective {
    private final int count;

    protected QuestObjective(int count) {
        this.count = Math.max(1, count);
    }

    public final int count() {
        return count;
    }

    public abstract Component description();

    /** @param counted events counted since the quest was accepted */
    public int progress(ServerPlayer player, int counted) {
        return Math.min(counted, count);
    }

    /** Called once when the finished quest is handed in. */
    public void handIn(ServerPlayer player) {
    }
}
