package com.wildcrownpeoples.city;

import com.wildcrownpeoples.People;
import com.wildcrownpeoples.WildcrownPeoples;
import com.wildcrownpeoples.entity.Member;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;

import java.lang.ref.SoftReference;
import java.util.UUID;

/** The whole city as one piece; every chunk takes its part from the same plan. */
public final class CityPiece extends StructurePiece {
    private final BlockPos middle;
    private final long seed;
    private final int[] grounds;
    private SoftReference<CityPlan> plan = new SoftReference<>(null);

    public CityPiece(BlockPos middle, long seed, int[] grounds) {
        super(WildcrownPeoples.CITY_PIECE.get(), 0, box(middle, grounds));
        this.middle = middle;
        this.seed = seed;
        this.grounds = grounds;
    }

    public CityPiece(CompoundTag tag) {
        super(WildcrownPeoples.CITY_PIECE.get(), tag);
        middle = new BlockPos(tag.getInt("X"), 0, tag.getInt("Z"));
        seed = tag.getLong("Seed");
        grounds = tag.getIntArray("Grounds");
    }

    private static BoundingBox box(BlockPos middle, int[] grounds) {
        int lowest = grounds[0];
        for (int ground : grounds) {
            lowest = Math.min(lowest, ground);
        }
        return new BoundingBox(middle.getX() - CityPlan.REACH, lowest - 10, middle.getZ() - CityPlan.REACH,
                middle.getX() + CityPlan.REACH, CityPlan.deck(grounds) + 46, middle.getZ() + CityPlan.REACH);
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("X", middle.getX());
        tag.putInt("Z", middle.getZ());
        tag.putLong("Seed", seed);
        tag.putIntArray("Grounds", grounds);
    }

    /** Several threads may make land at once. */
    public synchronized CityPlan plan() {
        CityPlan made = plan.get();
        if (made == null) {
            made = new CityPlan(seed, grounds);
            plan = new SoftReference<>(made);
        }
        return made;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        CityPlan city = plan();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (var entry : city.blocks.long2ObjectEntrySet()) {
            at.set(entry.getLongKey()).move(middle);
            if (!box.isInside(at)) {
                continue;
            }
            BlockState state = entry.getValue();
            BlockState before = level.getBlockState(at);
            if (before.is(Blocks.BEDROCK)) {
                continue;
            }
            if (state == null) {
                if (!before.isAir()) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            } else {
                level.setBlock(at, state, Block.UPDATE_CLIENTS);
            }
        }
        for (BlockPos chest : city.chests) {
            BlockPos place = chest.offset(middle);
            if (box.isInside(place) && level.getBlockEntity(place) instanceof RandomizableContainerBlockEntity container) {
                container.setLootTable(WildcrownPeoples.id("chests/tree_city"), random.nextLong());
            }
        }
        UUID group = new UUID(seed, 0x77696C6463726F77L);
        for (int i = 0; i < city.elves.size(); i++) {
            BlockPos place = city.elves.get(i).offset(middle);
            if (!box.isInside(place)) {
                continue;
            }
            Member elf = WildcrownPeoples.TYPES.get(People.ELF).get().create(level.getLevel());
            elf.moveTo(place.getX() + 0.5, place.getY(), place.getZ() + 0.5, random.nextFloat() * 360, 0);
            elf.finalizeSpawn(level, level.getCurrentDifficultyAt(place), MobSpawnType.STRUCTURE, null, null);
            elf.join(group);
            elf.setPersistenceRequired();
            elf.restrictTo(new BlockPos(middle.getX(), place.getY(), middle.getZ()), 46);
            if (i == 0) {
                elf.makeLeader();
            }
            level.addFreshEntityWithPassengers(elf);
        }
    }
}
