package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** The villagers use the blocks of Realistic Life, if that mod is there. Everybody keeps their clothes on. */
public final class Toilet {
    static final TagKey<Block> TOILETS = TagKey.create(Registries.BLOCK, new ResourceLocation("realisticlife", "toilets"));
    private static final DustParticleOptions DROPS = new DustParticleOptions(new Vector3f(0.95F, 0.85F, 0.35F), 0.35F);

    /** detail of a scene: how the villager does it. */
    public static final int STANDS = 0;
    public static final int SQUATS = 1;
    public static final int ON_TOILET = 2;

    /** How many different poses there are for each of the three. */
    public static final int[] POSES = {4, 6, 4};

    private Toilet() {
    }

    public static int how(int detail) {
        return detail % 3;
    }

    /** Which of the poses. */
    public static int pose(int detail) {
        return detail / 3;
    }

    /** Another pose than the last time. The first two ways to squat are only for the small need, the last two only for the big one. */
    public static int detail(VillagerEntityMCA npc, Act act, int how) {
        int first = how == SQUATS && act == Act.POOP ? 2 : 0;
        int count = how == SQUATS ? 4 : POSES[how];
        String key = "McaTogetherPose" + how + act.id();
        int last = npc.getPersistentData().getInt(key);
        int next = (last + 1 + npc.getRandom().nextInt(count - 1)) % count;
        npc.getPersistentData().putInt(key, next);
        return how + 3 * (first + next);
    }

    @Nullable
    private static Block block(String name) {
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("realisticlife", name));
        return block == null || block == Blocks.AIR ? null : block;
    }

    static void effects(Scene scene, ServerLevel level) {
        VillagerEntityMCA npc = scene.npc;
        int how = how(scene.detail);
        int length = scene.length();
        if (scene.act == Act.PEE) {
            pee(scene, level, how, length);
        } else {
            poop(scene, level, how == ON_TOILET, length);
        }
        if (scene.age == length - 30) {
            Sounds.relieved(npc, 0.6F);
        }
        if (scene.age == length - 12) {
            Remarks.relieved(npc);
        } else if (scene.age % 20 == 10 && !scene.noticed) {
            scene.noticed = Remarks.disturbed(npc);
        }
    }

    private static void pee(Scene scene, ServerLevel level, int how, int length) {
        VillagerEntityMCA npc = scene.npc;
        float strength = Stream.strength(scene.age, length);
        if (scene.age == 22 && npc.getRandom().nextInt(3) == 0) {
            Sounds.strains(npc, 0.25F);
        }
        if (scene.age == Math.min(40, length / 5) + 24) {
            Sounds.eased(npc, 0.4F);
        }
        if (strength <= 0) {
            return;
        }
        boolean sits = how == ON_TOILET;
        Stream stream = sits ? null : Stream.trace(npc, npc.position(), scene.npcYaw, how == STANDS, how == STANDS ? 0 : 0.42F, strength, npc.getRawScaleFactor());
        boolean bowl = sits || stream.hit() != null && level.getBlockState(stream.hit().getBlockPos()).is(TOILETS);
        Vec3 end = sits ? npc.position() : stream.end();
        boolean weak = Stream.strength(scene.age + 12, length) < 0.5F && scene.age > length / 2;
        if (weak) {
            if (scene.age % 9 == 0) {
                Sounds.play(npc, Sounds.DROPS, end, 0.35F);
            }
        } else if (scene.age % 20 == 0) {
            // The pieces overlap, so that it runs without a gap.
            Sounds.play(npc, bowl ? Sounds.STREAM_BOWL : Sounds.STREAM_GROUND, end, 0.2F + 0.35F * strength);
        }
        if (!sits && stream.hit() != null && scene.age % 3 == 0) {
            level.sendParticles(DROPS, end.x, end.y, end.z, 2, 0.06, 0.02, 0.06, 0);
        }
        if (scene.age == length / 5 && !bowl && block("puddle") != null) {
            leave(level, npc, BlockPos.containing(end.add(0, 0.05, 0)), block("puddle").defaultBlockState(), left(scene));
        }
    }

    private static void poop(Scene scene, ServerLevel level, boolean onToilet, int length) {
        VillagerEntityMCA npc = scene.npc;
        Vec3 behind = npc.position().add(Vec3.directionFromRotation(0, scene.npcYaw).scale(-0.35));
        for (int push = 0; push < 3; push++) {
            int at = Scene.push(push, length);
            if (scene.age == at - 6) {
                Sounds.strains(npc, 0.7F);
            } else if (scene.age == at + 6 && npc.getRandom().nextInt(4) > 0) {
                Sounds.play(npc, Sounds.FART, behind, 0.5F);
            } else if (scene.age == at + 16) {
                Sounds.play(npc, Sounds.SQUELCH, behind, 0.35F);
            } else if (scene.age == at + 30) {
                Sounds.play(npc, onToilet ? Sounds.PLOP : Sounds.THUD, behind, 0.5F);
            } else if (scene.age == at + 42 && push < 2) {
                Sounds.eased(npc, 0.35F);
            }
        }
        if (scene.age == Scene.push(2, length) + 30 && !onToilet && block("waste") != null) {
            leave(level, npc, BlockPos.containing(behind.add(0, 0.1, 0)), block("waste").defaultBlockState(), left(scene));
        }
    }

    /** At the right place, otherwise right next to it: there may be grass or an edge. */
    private static void leave(ServerLevel level, VillagerEntityMCA npc, BlockPos pos, net.minecraft.world.level.block.state.BlockState state, long ticks) {
        Litter litter = Litter.of(level);
        if (litter.put(level, pos, state, ticks) || litter.put(level, npc.blockPosition(), state, ticks)) {
            return;
        }
        for (BlockPos near : BlockPos.betweenClosed(npc.blockPosition().offset(-1, 0, -1), npc.blockPosition().offset(1, 0, 1))) {
            if (litter.put(level, near.immutable(), state, ticks)) {
                return;
            }
        }
    }

    /** Three minutes unless the config says otherwise, counted from the moment when the villager is done. */
    private static long left(Scene scene) {
        return scene.length() - scene.age + Config.VANISH_SECONDS.get() * 20L;
    }
}
