package com.enderguardian.world;

import com.enderguardian.EnderGuardian;
import com.enderguardian.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** Three designs around the same heart: a Memory Stone and a chest. */
public final class ShrinePiece extends StructurePiece {
    public static final int DESIGNS = 3;
    private static final ResourceLocation LOOT = EnderGuardian.id("chests/dragon_shrine");
    private static final int SIZE = 17;
    private static final int MIDDLE = SIZE / 2;
    /** Rows below the floor, so that no shrine hangs in the air. */
    private static final int BASE = 5;

    private static final BlockState FLOOR = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
    private static final BlockState WORN = Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
    private static final BlockState PURPUR = Blocks.PURPUR_BLOCK.defaultBlockState();
    private static final BlockState PILLAR = Blocks.PURPUR_PILLAR.defaultBlockState();
    private static final BlockState OBSIDIAN = Blocks.CRYING_OBSIDIAN.defaultBlockState();
    private static final BlockState LIGHT = Blocks.END_ROD.defaultBlockState();
    private static final BlockState GOLD = Blocks.GOLD_BLOCK.defaultBlockState();
    private static final BlockState AMETHYST = Blocks.AMETHYST_BLOCK.defaultBlockState();

    private final int design;

    public ShrinePiece(BlockPos ground, int design) {
        super(ModRegistry.SHRINE_PIECE.get(), 0, new BoundingBox(ground.getX() - MIDDLE, ground.getY() - BASE, ground.getZ() - MIDDLE,
                ground.getX() + MIDDLE, ground.getY() + 12, ground.getZ() + MIDDLE));
        this.design = design;
        setOrientation(Direction.SOUTH);
    }

    public ShrinePiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(ModRegistry.SHRINE_PIECE.get(), tag);
        design = tag.getInt("Design");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("Design", design);
    }

    /** Each chunk draws its part, therefore nothing here may depend on the given random source except loot. */
    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box,
                            ChunkPos chunk, BlockPos pivot) {
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                double distance = Math.hypot(x - MIDDLE, z - MIDDLE);
                if (distance > 8.3) {
                    continue;
                }
                for (int y = BASE; y <= BASE + 10; y++) {
                    placeBlock(level, Blocks.AIR.defaultBlockState(), x, y, z, box);
                }
                boolean worn = noise(x, z) < 0.3;
                placeBlock(level, distance > 7.2 ? PURPUR : distance > 5.4 && distance < 6.4 ? OBSIDIAN : worn ? WORN : FLOOR, x, BASE - 1, z, box);
                if (distance < 7.0) {
                    fillColumnDown(level, Blocks.END_STONE_BRICKS.defaultBlockState(), x, BASE - 2, z, box);
                }
            }
        }
        switch (design) {
            case 0 -> circle(level, box);
            case 1 -> temple(level, box);
            default -> bones(level, box);
        }
        // The heart
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                placeBlock(level, x == 0 && z == 0 ? GOLD : PURPUR, MIDDLE + x, BASE, MIDDLE + z, box);
            }
        }
        placeBlock(level, ModRegistry.MEMORY_STONE.get().defaultBlockState(), MIDDLE, BASE + 1, MIDDLE, box);
        createChest(level, box, random, MIDDLE, BASE, MIDDLE + 4, LOOT);
    }

    private double noise(int x, int z) {
        long seed = (boundingBox.minX() + x) * 341873128712L + (boundingBox.minZ() + z) * 132897987541L;
        return RandomSource.create(seed).nextDouble();
    }

    /** A ring of obelisks, some of them broken. */
    private void circle(WorldGenLevel level, BoundingBox box) {
        for (int i = 0; i < 8; i++) {
            int x = MIDDLE + (int) Math.round(Math.cos(i * Math.PI / 4.0) * 6.5);
            int z = MIDDLE + (int) Math.round(Math.sin(i * Math.PI / 4.0) * 6.5);
            int height = noise(x, z) < 0.35 ? 2 : 5 + i % 2;
            for (int y = 0; y < height; y++) {
                placeBlock(level, y == 0 ? OBSIDIAN : PILLAR, x, BASE + y, z, box);
            }
            if (height > 4) {
                placeBlock(level, AMETHYST, x, BASE + height, z, box);
                placeBlock(level, LIGHT, x, BASE + height + 1, z, box);
            }
        }
    }

    /** Four corner pillars that carry a broken roof with an opening for somebody with wings. */
    private void temple(WorldGenLevel level, BoundingBox box) {
        for (int x : new int[]{-5, 5}) {
            for (int z : new int[]{-5, 5}) {
                for (int y = 0; y < 7; y++) {
                    placeBlock(level, PILLAR, MIDDLE + x, BASE + y, MIDDLE + z, box);
                    if (y == 0 || y == 6) {
                        placeBlock(level, PURPUR, MIDDLE + x - Integer.signum(x), BASE + y, MIDDLE + z, box);
                        placeBlock(level, PURPUR, MIDDLE + x, BASE + y, MIDDLE + z - Integer.signum(z), box);
                    }
                }
                placeBlock(level, LIGHT, MIDDLE + x, BASE + 8, MIDDLE + z, box);
            }
        }
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                boolean edge = Math.max(Math.abs(x), Math.abs(z)) >= 4;
                if (edge && noise(MIDDLE + x, MIDDLE + z) > 0.22) {
                    placeBlock(level, Math.max(Math.abs(x), Math.abs(z)) == 5 ? PURPUR : FLOOR, MIDDLE + x, BASE + 7, MIDDLE + z, box);
                }
            }
        }
    }

    /** The ribs and the skull of one who did not fly away. */
    private void bones(WorldGenLevel level, BoundingBox box) {
        BlockState upright = Blocks.BONE_BLOCK.defaultBlockState();
        BlockState across = upright.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState along = upright.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        for (int z = -6; z <= 6; z++) {
            placeBlock(level, along, MIDDLE, BASE + 6, MIDDLE + z, box);
            if (z % 3 == 0) {
                for (int side : new int[]{-1, 1}) {
                    placeBlock(level, across, MIDDLE + side, BASE + 6, MIDDLE + z, box);
                    placeBlock(level, across, MIDDLE + side * 2, BASE + 6, MIDDLE + z, box);
                    placeBlock(level, across, MIDDLE + side * 3, BASE + 5, MIDDLE + z, box);
                    for (int y = 0; y < 5; y++) {
                        placeBlock(level, upright, MIDDLE + side * 4, BASE + y, MIDDLE + z, box);
                    }
                }
            }
        }
        for (int x = -1; x <= 1; x++) {
            for (int y = 4; y <= 6; y++) {
                placeBlock(level, y == 5 && x != 0 ? AMETHYST : along, MIDDLE + x, BASE + y, MIDDLE - 7, box);
            }
            placeBlock(level, along, MIDDLE + x, BASE + 4, MIDDLE - 8, box);
        }
        placeBlock(level, upright, MIDDLE - 1, BASE + 7, MIDDLE - 7, box);
        placeBlock(level, upright, MIDDLE + 1, BASE + 7, MIDDLE - 7, box);
    }
}
