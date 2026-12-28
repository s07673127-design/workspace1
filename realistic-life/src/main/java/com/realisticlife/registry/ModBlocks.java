package com.realisticlife.registry;

import com.realisticlife.RealisticLife;
import com.realisticlife.world.PrivyBlock;
import com.realisticlife.world.PuddleBlock;
import com.realisticlife.world.UrineLiquidBlock;
import com.realisticlife.world.WashingTubBlock;
import com.realisticlife.world.WasteBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, RealisticLife.MOD_ID);
    /** Blocks that take the result of an interaction; open to data packs. */
    public static final TagKey<Block> TOILETS = TagKey.create(Registries.BLOCK, RealisticLife.id("toilets"));

    public static final RegistryObject<WasteBlock> WASTE = BLOCKS.register("waste", () -> new WasteBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.3F).sound(SoundType.MUD).noCollission()
                    .noOcclusion().pushReaction(PushReaction.BLOCK)));
    public static final RegistryObject<PuddleBlock> PUDDLE = BLOCKS.register("puddle", () -> new PuddleBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).instabreak().sound(SoundType.SLIME_BLOCK)
                    .noCollission().noOcclusion().replaceable().noLootTable().pushReaction(PushReaction.DESTROY)));
    public static final RegistryObject<LiquidBlock> URINE = BLOCKS.register("urine", () -> new UrineLiquidBlock(
            BlockBehaviour.Properties.copy(Blocks.WATER).mapColor(MapColor.COLOR_YELLOW)));
    public static final RegistryObject<WashingTubBlock> WASHING_TUB = BLOCKS.register("washing_tub", () ->
            new WashingTubBlock(BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS).noOcclusion()));
    public static final RegistryObject<PrivyBlock> PRIVY = BLOCKS.register("privy", () ->
            new PrivyBlock(BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS).noOcclusion()));

    private ModBlocks() {
    }
}
