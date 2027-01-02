package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** The villagers use the blocks of Realistic Life, if that mod is there. Everybody keeps their clothes on. */
final class Toilet {
    private static final TagKey<Block> TOILETS = TagKey.create(Registries.BLOCK, new ResourceLocation("realisticlife", "toilets"));
    private static final DustParticleOptions DROPS = new DustParticleOptions(new Vector3f(0.95F, 0.85F, 0.35F), 0.35F);

    /** detail of a scene: how the villager does it. */
    static final int STANDS = 0;
    static final int SQUATS = 1;
    static final int ON_TOILET = 2;

    private Toilet() {
    }

    @Nullable
    private static Block block(String name) {
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("realisticlife", name));
        return block == null || block == Blocks.AIR ? null : block;
    }

    @Nullable
    static BlockPos nearest(VillagerEntityMCA npc) {
        return BlockPos.findClosestMatch(npc.blockPosition(), 20, 5, pos -> npc.level().getBlockState(pos).is(TOILETS) && npc.level().getBlockState(pos.above()).isAir()).orElse(null);
    }

    /** On dry ground two or three blocks from the nearest water, never in it. */
    @Nullable
    static Vec3 nearWater(VillagerEntityMCA npc) {
        ServerLevel level = Mca.level(npc);
        BlockPos water = BlockPos.findClosestMatch(npc.blockPosition(), 20, 5, pos -> level.getFluidState(pos).is(FluidTags.WATER) && level.getBlockState(pos.above()).isAir()).orElse(null);
        if (water == null) {
            return null;
        }
        return BlockPos.findClosestMatch(water, 4, 2, pos -> isDry(level, pos) && isShore(level, pos))
                .map(Vec3::atBottomCenterOf).filter(place -> npc.getNavigation().createPath(place.x, place.y, place.z, 1) != null).orElse(null);
    }

    private static boolean isDry(ServerLevel level, BlockPos pos) {
        return level.isEmptyBlock(pos)
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP);
    }

    /** No water right next to it, so that nothing ends up in there. */
    private static boolean isShore(ServerLevel level, BlockPos pos) {
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 0, 1))) {
            if (!level.getFluidState(near).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Near water, otherwise somewhere outside, away from others. */
    @Nullable
    static Vec3 quietPlace(VillagerEntityMCA npc) {
        Vec3 shore = nearWater(npc);
        if (shore != null) {
            return shore;
        }
        for (int i = 0; i < 12; i++) {
            Vec3 place = DefaultRandomPos.getPos(npc, 16, 5);
            if (place != null && npc.level().canSeeSky(BlockPos.containing(place).above())
                    && npc.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                    npc.getBoundingBox().move(place.subtract(npc.position())).inflate(5), other -> other != npc).isEmpty()) {
                return place;
            }
        }
        return DefaultRandomPos.getPos(npc, 10, 4);
    }

    private static final int STARE = 30;

    /** Somebody looks at them from near for a second and a half. Partner and family may. */
    @Nullable
    private static ServerPlayer watcher(VillagerEntityMCA npc) {
        ServerPlayer watcher = null;
        for (ServerPlayer player : Mca.level(npc).players()) {
            String key = "McaTogetherStare";
            if (player.isSpectator() || player.isInvisible() || player.distanceToSqr(npc) > 144 || Mca.isPartner(npc, player) || Mca.isFamily(npc, player)) {
                continue;
            }
            Vec3 way = npc.getEyePosition().add(0, -0.4, 0).subtract(player.getEyePosition());
            boolean looks = way.normalize().dot(player.getViewVector(1)) > 0.96 && player.hasLineOfSight(npc);
            int long_ = looks ? player.getPersistentData().getInt(key) + 5 : 0;
            player.getPersistentData().putInt(key, long_);
            if (long_ >= STARE) {
                player.getPersistentData().putInt(key, 0);
                watcher = player;
            }
        }
        return watcher;
    }

    private static void caught(Scene scene, ServerPlayer player) {
        VillagerEntityMCA npc = scene.npc;
        boolean near = npc.distanceTo(player) < 4;
        Mca.say(npc, player, (near ? "shame.push." : "shame.run.") + (1 + npc.getRandom().nextInt(2)));
        Mca.level(npc).sendParticles(net.minecraft.core.particles.ParticleTypes.ANGRY_VILLAGER, npc.getX(), npc.getY() + 1.7, npc.getZ(), 3, 0.3, 0.2, 0.3, 0);
        Scenes.end(scene, false);
        if (near) {
            npc.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            player.knockback(0.9, npc.getX() - player.getX(), npc.getZ() - player.getZ());
            player.hurtMarked = true;
        }
        Everyday.flee(npc, scene.act, player);
    }

    static void effects(Scene scene, ServerLevel level) {
        VillagerEntityMCA npc = scene.npc;
        if (Config.PRIVACY.get() && scene.age % 5 == 0 && scene.age > 20) {
            ServerPlayer watcher = watcher(npc);
            if (watcher != null) {
                caught(scene, watcher);
                return;
            }
        }
        boolean onToilet = scene.detail == ON_TOILET;
        int length = scene.length();
        if (scene.act == Act.PEE && scene.age > 40 && scene.age < length - 40) {
            if (scene.age % 2 == 0 && scene.detail == STANDS) {
                // An arc of drops away from the body.
                Vec3 ahead = Vec3.directionFromRotation(0, scene.npcYaw);
                double t = npc.getRandom().nextDouble();
                Vec3 at = npc.position().add(ahead.scale(0.25 + 0.75 * t)).add(0, 0.72 + 0.15 * t - 0.85 * t * t, 0);
                level.sendParticles(DROPS, at.x, at.y, at.z, 2, 0.01, 0.02, 0.01, 0);
            }
            if (scene.age % 18 == 0) {
                Sounds.play(npc, Sounds.DROPS, npc.position(), 0.35F);
            }
            if (scene.age == 120 && !onToilet && block("puddle") != null) {
                Vec3 ahead = Vec3.directionFromRotation(0, scene.npcYaw).scale(scene.detail == STANDS ? 1 : 0.4);
                leave(level, npc, BlockPos.containing(npc.position().add(ahead).add(0, 0.1, 0)), block("puddle").defaultBlockState(), left(scene));
            }
        }
        if (scene.act == Act.PEE && scene.age == 22) {
            Sounds.strains(npc, 0.35F);
        }
        if (scene.age == length - 30) {
            Sounds.relieved(npc);
        }
        if (scene.act == Act.POOP) {
            for (int push = 0; push < 3; push++) {
                int at = Scene.push(push, length);
                if (scene.age == at - 6) {
                    Sounds.strains(npc, 0.7F);
                } else if (scene.age == at + 12 && npc.getRandom().nextInt(7) == 0) {
                    Sounds.play(npc, Sounds.FART, npc.position(), 0.6F);
                } else if (scene.age == at + 30) {
                    Sounds.play(npc, Sounds.PLOP, npc.position(), 0.5F);
                }
            }
        }
        if (scene.act == Act.POOP && scene.age == Scene.push(2, length) + 30) {
            if (!onToilet && block("waste") != null) {
                Vec3 behind = Vec3.directionFromRotation(0, scene.npcYaw).scale(-0.35);
                leave(level, npc, BlockPos.containing(npc.position().add(behind).add(0, 0.1, 0)), block("waste").defaultBlockState(), left(scene));
            }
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
