package com.wildcrownpeoples;

import com.wildcrownpeoples.entity.Member;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Lets groups of raiders and samurai appear out of sight of a player, as the game does with its patrols. */
public final class GroupSpawner {
    private static final TagKey<Biome> DESERTS = TagKey.create(Registries.BIOME, WildcrownPeoples.id("desert_raiders"));
    private static final TagKey<Biome> CHERRIES = TagKey.create(Registries.BIOME, WildcrownPeoples.id("samurai"));

    private GroupSpawner() {
    }

    @SubscribeEvent
    public static void onTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || level.dimension() != ServerLevel.OVERWORLD
                || level.getGameTime() % (Config.PAUSE.get() * 20L) != 0 || level.getDifficulty() == Difficulty.PEACEFUL
                || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) {
            return;
        }
        for (ServerPlayer player : List.copyOf(level.players())) {
            if (!player.isSpectator() && level.random.nextInt(100) < Config.CHANCE.get()) {
                near(level, player.blockPosition());
            }
        }
    }

    /** Tries a few places around here; nothing happens where land is not finished yet or a group is near already. */
    public static List<Member> near(ServerLevel level, BlockPos centre) {
        RandomSource random = level.random;
        for (int i = 0; i < 8; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = 32 + random.nextInt(32);
            int x = Mth.floor(centre.getX() + Math.cos(angle) * distance);
            int z = Mth.floor(centre.getZ() + Math.sin(angle) * distance);
            if (!level.hasChunksAt(x - 8, z - 8, x + 8, z + 8)) {
                continue;
            }
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            People people = people(level.getBiome(at));
            if (people != null && !level.getEntitiesOfClass(Member.class, new AABB(centre).inflate(128), other -> other.people().takesToll()).isEmpty()) {
                return List.of();
            }
            if (people != null && level.getFluidState(at.below()).isEmpty() && level.getBlockState(at.below()).isSolid()) {
                return group(level, people, at);
            }
        }
        return List.of();
    }

    @Nullable
    public static People people(Holder<Biome> biome) {
        if (Config.RAIDERS.get() && biome.is(DESERTS)) {
            return People.RAIDER;
        }
        if (Config.SAMURAI.get() && biome.is(CHERRIES)) {
            return People.SAMURAI;
        }
        return null;
    }

    public static List<Member> group(ServerLevel level, People people, BlockPos at) {
        int least = Config.SMALLEST.get();
        int count = least + level.random.nextInt(Math.max(1, Config.LARGEST.get() - least + 1));
        UUID id = UUID.randomUUID();
        List<Member> members = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            BlockPos spot = i == 0 ? at : level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    at.offset(level.random.nextInt(7) - 3, 0, level.random.nextInt(7) - 3));
            if (i > 0 && Math.abs(spot.getY() - at.getY()) > 4) {
                spot = at;
            }
            Member member = WildcrownPeoples.TYPES.get(people).get().create(level);
            member.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, level.random.nextFloat() * 360, 0);
            member.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), MobSpawnType.PATROL, null, null);
            member.join(id);
            if (i == 0) {
                member.makeLeader();
            }
            if (level.addFreshEntity(member)) {
                members.add(member);
            }
        }
        return members;
    }
}
