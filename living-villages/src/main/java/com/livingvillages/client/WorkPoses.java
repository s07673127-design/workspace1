package com.livingvillages.client;

import com.livingvillages.work.Pose;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;

/** What the client knows about working villagers around it. */
public final class WorkPoses {
    static final class State {
        final Pose pose;
        @Nullable
        final BlockPos target;
        /** Vanilla villagers never advance their arm swing, so it is counted here. */
        int swing = -1;

        State(Pose pose, @Nullable BlockPos target) {
            this.pose = pose;
            this.target = target;
        }

        float swingProgress(float partial) {
            return swing < 0 ? 0.0F : Math.min(1.0F, (swing + partial) / SWING_TICKS);
        }
    }

    private static final int SWING_TICKS = 7;
    static final Int2ObjectMap<State> STATES = new Int2ObjectOpenHashMap<>();

    private WorkPoses() {
    }

    public static void set(int entity, Pose pose, @Nullable BlockPos target) {
        if (pose == Pose.NONE) {
            STATES.remove(entity);
        } else {
            STATES.put(entity, new State(pose, target));
        }
    }

    @Nullable
    static State get(Entity entity) {
        return STATES.isEmpty() ? null : STATES.get(entity.getId());
    }

    static void clear() {
        STATES.clear();
    }

    static void tick() {
        var level = Minecraft.getInstance().level;
        if (level == null || STATES.isEmpty()) {
            return;
        }
        STATES.int2ObjectEntrySet().removeIf(e -> {
            Entity entity = level.getEntity(e.getIntKey());
            if (entity == null || !entity.isAlive()) {
                return entity != null;
            }
            State s = e.getValue();
            if (entity.getType() == EntityType.VILLAGER && entity instanceof Villager v) {
                if (v.swinging) {
                    v.swinging = false;
                    s.swing = 0;
                } else if (s.swing >= 0 && ++s.swing >= SWING_TICKS) {
                    s.swing = -1;
                }
            }
            return false;
        });
    }
}
