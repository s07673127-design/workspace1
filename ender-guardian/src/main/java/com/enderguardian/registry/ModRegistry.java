package com.enderguardian.registry;

import com.enderguardian.EnderGuardian;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.world.MemoryStoneBlock;
import com.enderguardian.world.ShrinePiece;
import com.enderguardian.world.ShrineStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModRegistry {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, EnderGuardian.MOD_ID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, EnderGuardian.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, EnderGuardian.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, EnderGuardian.MOD_ID);
    private static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, EnderGuardian.MOD_ID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, EnderGuardian.MOD_ID);

    /** Never saved: she is where she is needed, see DragonManager. */
    public static final RegistryObject<EntityType<GuardianDragon>> GUARDIAN_DRAGON = ENTITIES.register("guardian_dragon",
            () -> EntityType.Builder.of(GuardianDragon::new, MobCategory.MISC).sized(4.4F, 4.2F).fireImmune().noSave()
                    .clientTrackingRange(10).updateInterval(1).setShouldReceiveVelocityUpdates(false).build("guardian_dragon"));
    public static final RegistryObject<Block> MEMORY_STONE = BLOCKS.register("memory_stone", () -> new MemoryStoneBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).noLootTable().noOcclusion()
                    .lightLevel(state -> 9).sound(SoundType.AMETHYST)));
    public static final RegistryObject<Item> MEMORY_STONE_ITEM = ITEMS.register("memory_stone",
            () -> new BlockItem(MEMORY_STONE.get(), new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> DRAGON_RELIC = ITEMS.register("dragon_relic",
            () -> new Item(new Item.Properties().stacksTo(16).rarity(Rarity.RARE).fireResistant()));
    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.enderguardian")).icon(() -> new ItemStack(DRAGON_RELIC.get()))
            .displayItems((parameters, output) -> {
                output.accept(DRAGON_RELIC.get());
                output.accept(MEMORY_STONE_ITEM.get());
            }).build());
    public static final RegistryObject<StructureType<ShrineStructure>> SHRINE_TYPE = STRUCTURES.register("dragon_shrine",
            () -> () -> ShrineStructure.CODEC);
    public static final RegistryObject<StructurePieceType> SHRINE_PIECE = PIECES.register("dragon_shrine", () -> ShrinePiece::new);
    public static final ResourceKey<Structure> DRAGON_SHRINE = ResourceKey.create(Registries.STRUCTURE, EnderGuardian.id("dragon_shrine"));

    private ModRegistry() {
    }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
        STRUCTURES.register(bus);
        PIECES.register(bus);
        bus.addListener((EntityAttributeCreationEvent event) -> event.put(GUARDIAN_DRAGON.get(), GuardianDragon.attributes().build()));
    }
}
