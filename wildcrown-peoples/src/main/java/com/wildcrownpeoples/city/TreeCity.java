package com.wildcrownpeoples.city;

import com.mojang.serialization.Codec;
import com.wildcrownpeoples.WildcrownPeoples;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** Six giant trees with decks, huts, bridges and winding stairs: a city of the elves. */
public final class TreeCity extends Structure {
    public static final Codec<TreeCity> CODEC = simpleCodec(TreeCity::new);

    public TreeCity(StructureSettings settings) {
        super(settings);
    }

    private static int ground(GenerationContext context, int x, int z, Heightmap.Types type) {
        return context.chunkGenerator().getFirstFreeHeight(x, z, type, context.heightAccessor(), context.randomState());
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        int y = ground(context, x, z, Heightmap.Types.WORLD_SURFACE_WG);
        // Not in a lake or the sea.
        if (y - ground(context, x, z, Heightmap.Types.OCEAN_FLOOR_WG) > 1 || y + CityPlan.TALL + 4 > context.heightAccessor().getMaxBuildHeight()) {
            return Optional.empty();
        }
        return Optional.of(new GenerationStub(new BlockPos(x, y, z), builder -> {
            long seed = context.random().nextLong();
            int[] grounds = new int[CityPlan.TREES];
            for (int i = 0; i < grounds.length; i++) {
                BlockPos foot = CityPlan.foot(seed, i);
                grounds[i] = ground(context, x + foot.getX(), z + foot.getZ(), Heightmap.Types.OCEAN_FLOOR_WG);
            }
            builder.addPiece(new CityPiece(new BlockPos(x, 0, z), seed, grounds));
        }));
    }

    @Override
    public StructureType<?> type() {
        return WildcrownPeoples.TREE_CITY.get();
    }
}
