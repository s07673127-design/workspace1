package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Wind: the fuller somebody is, the more often. They are embarrassed about it, and whoever stands near says something too. */
public final class Gas {
    private static final DustParticleOptions CLOUD = new DustParticleOptions(new Vector3f(0.62F, 0.68F, 0.35F), 0.9F);
    private static final int FROM = 25;

    private record Later(VillagerEntityMCA npc, long when, Runnable what) {
    }

    private static final List<Later> LATER = new ArrayList<>();
    /** Nobody wants to read the same apology every few seconds. */
    private static final Map<ServerPlayer, Long> HEARD = new WeakHashMap<>();

    /** For the tests: what is said in chat. */
    @org.jetbrains.annotations.Nullable
    public static java.util.function.Consumer<String> SAID;

    private Gas() {
    }

    /** Seconds between two of them on average, 0 for never: five minutes at first, half a minute when it is urgent. */
    public static int seconds(int need) {
        if (need < FROM) {
            return 0;
        }
        float full = (Mth.clamp(need, FROM, 100) - FROM) / (100F - FROM);
        return Math.round(Mth.lerp((float) Math.sqrt(full), 300, 30));
    }

    /** Once a second. */
    static void tick(VillagerEntityMCA npc) {
        int seconds = seconds(Everyday.need(npc, Act.POOP));
        if (Config.FARTS.get() && seconds > 0 && Scenes.of(npc) == null && !npc.isInWater() && npc.getRandom().nextInt(seconds) == 0) {
            let(npc);
        }
    }

    public static void let(VillagerEntityMCA npc) {
        ServerLevel level = Mca.level(npc);
        Vec3 behind = npc.position().add(Vec3.directionFromRotation(0, npc.yBodyRot).scale(-0.3)).add(0, npc.getBbHeight() * 0.42, 0);
        Sounds.play(npc, Sounds.FART, behind, 0.6F);
        level.sendParticles(CLOUD, behind.x, behind.y, behind.z, 6, 0.12, 0.08, 0.12, 0.01);
        if (npc.isSleeping()) {
            return;
        }
        List<VillagerEntityMCA> near = level.getEntitiesOfClass(VillagerEntityMCA.class, npc.getBoundingBox().inflate(5), other -> other != npc && Scenes.of(other) == null
                && Mca.isFree(other) && other.hasLineOfSight(npc));
        ServerPlayer player = null;
        for (ServerPlayer each : level.players()) {
            if (!each.isSpectator() && each.distanceTo(npc) < 7 && npc.hasLineOfSight(each) && (player == null || each.distanceTo(npc) < player.distanceTo(npc))) {
                player = each;
            }
        }
        if (player == null && near.isEmpty()) {
            return;
        }
        LivingEntity witness = player != null ? player : near.get(0);
        later(npc, 14, () -> {
            npc.getLookControl().setLookAt(witness);
            level.sendParticles(ParticleTypes.SPLASH, npc.getX(), npc.getEyeY() + 0.3, npc.getZ(), 8, 0.2, 0.05, 0.2, 0);
            // Most of the time they say sorry, sometimes they look for excuses.
            say(npc, (npc.getRandom().nextInt(4) > 0 ? "fart.sorry." : "fart.excuse.") + (1 + npc.getRandom().nextInt(4)), true);
        });
        for (int i = 0; i < Math.min(3, near.size()); i++) {
            VillagerEntityMCA other = near.get(i);
            boolean speaks = i == 0;
            later(other, 34 + i * 8, () -> smell(other, npc, speaks));
        }
    }

    /** Children find it funny, the others take a few steps back. */
    private static void smell(VillagerEntityMCA other, VillagerEntityMCA from, boolean speaks) {
        other.getLookControl().setLookAt(from);
        boolean child = !Mca.isAdult(other);
        if (speaks) {
            say(other, (child ? "fart.child." : "fart.near.") + (1 + other.getRandom().nextInt(4)), false);
        }
        if (child) {
            other.getJumpControl().jump();
            return;
        }
        Vec3 away = DefaultRandomPos.getPosAway(other, 6, 3, from.position());
        if (away != null && Scenes.of(other) == null && !Everyday.isWalking(other)) {
            other.getNavigation().moveTo(away.x, away.y, away.z, 0.6);
        }
    }

    /** @param first whether this begins a new exchange, which is not shown again and again */
    private static void say(VillagerEntityMCA npc, String what, boolean first) {
        long now = npc.level().getGameTime();
        for (ServerPlayer player : Mca.level(npc).players()) {
            long last = HEARD.getOrDefault(player, -1000L);
            if (player.distanceTo(npc) < 10 && (first ? now - last > 160 || now < last : now - last < 60)) {
                if (first) {
                    HEARD.put(player, now);
                }
                Mca.say(npc, player, what);
                if (SAID != null) {
                    SAID.accept(what);
                }
            }
        }
    }

    static void later(VillagerEntityMCA npc, int ticks, Runnable what) {
        LATER.add(new Later(npc, npc.level().getGameTime() + ticks, what));
    }

    /** Every tick of the server. */
    static void tick() {
        if (LATER.isEmpty()) {
            return;
        }
        List<Later> due = LATER.stream().filter(each -> each.npc.isRemoved() || each.npc.level().getGameTime() >= each.when).toList();
        LATER.removeAll(due);
        for (Later each : due) {
            if (each.npc.isAlive() && !each.npc.isRemoved() && !each.npc.isSleeping()) {
                each.what.run();
            }
        }
    }

    static void clear() {
        LATER.clear();
        HEARD.clear();
    }
}
