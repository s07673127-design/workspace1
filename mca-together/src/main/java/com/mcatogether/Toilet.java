package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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

    /** Somewhere outside, away from others. */
    @Nullable
    static Vec3 quietPlace(VillagerEntityMCA npc) {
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

    static void effects(Scene scene, ServerLevel level) {
        VillagerEntityMCA npc = scene.npc;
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
            if (scene.age % 16 == 0) {
                level.playSound(null, npc.blockPosition(), SoundEvents.WATER_AMBIENT, SoundSource.NEUTRAL, 0.12F, 1.9F);
            }
            if (scene.age == 120 && !onToilet && block("puddle") != null) {
                Vec3 ahead = Vec3.directionFromRotation(0, scene.npcYaw).scale(scene.detail == STANDS ? 1 : 0.4);
                Litter.of(level).put(level, BlockPos.containing(npc.position().add(ahead).add(0, 0.1, 0)), block("puddle").defaultBlockState(), left(scene));
            }
        }
        if (scene.act == Act.POOP && scene.age == length * 2 / 3) {
            level.playSound(null, npc.blockPosition(), SoundEvents.MUD_PLACE, SoundSource.NEUTRAL, 0.5F, 0.8F);
            if (!onToilet && block("waste") != null) {
                Vec3 behind = Vec3.directionFromRotation(0, scene.npcYaw).scale(-0.35);
                Litter.of(level).put(level, BlockPos.containing(npc.position().add(behind).add(0, 0.1, 0)), block("waste").defaultBlockState(), left(scene));
            }
        }
    }

    /** One minute, counted from the moment when the villager is done. */
    private static long left(Scene scene) {
        return scene.length() - scene.age + Config.VANISH_SECONDS.get() * 20L;
    }
}
