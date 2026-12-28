package com.enderguardian.world;

import com.enderguardian.registry.ModRegistry;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** A forgotten place of the dragons on an outer island. Like End Cities it needs solid ground on all sides. */
public final class ShrineStructure extends Structure {
    public static final Codec<ShrineStructure> CODEC = simpleCodec(ShrineStructure::new);
    private static final int LOWEST = 45;

    public ShrineStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos pos = getLowestYIn5by5BoxOffset7Blocks(context, Rotation.getRandom(context.random()));
        if (pos.getY() < LOWEST) {
            return Optional.empty();
        }
        int design = context.random().nextInt(ShrinePiece.DESIGNS);
        return Optional.of(new GenerationStub(pos, pieces -> pieces.addPiece(new ShrinePiece(pos, design))));
    }

    @Override
    public StructureType<?> type() {
        return ModRegistry.SHRINE_TYPE.get();
    }
}
