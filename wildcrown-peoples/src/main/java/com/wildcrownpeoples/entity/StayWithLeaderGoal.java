package com.wildcrownpeoples.entity;

import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** Members walk after their leader when they are too far behind. */
final class StayWithLeaderGoal extends Goal {
    private final Member member;
    private Member leader;
    private int wait;

    StayWithLeaderGoal(Member member) {
        this.member = member;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        // Elves live in their city and need not follow anybody.
        if (member.isLeader() || member.hasRestriction() || --wait > 0) {
            return false;
        }
        wait = 20 + member.getRandom().nextInt(20);
        leader = member.leader();
        return leader != null && member.distanceToSqr(leader) > 8 * 8;
    }

    @Override
    public boolean canContinueToUse() {
        return leader.isAlive() && member.distanceToSqr(leader) > 4 * 4 && !member.getNavigation().isDone();
    }

    @Override
    public void start() {
        member.getNavigation().moveTo(leader, 1.1);
    }

    @Override
    public void stop() {
        member.getNavigation().stop();
    }
}
