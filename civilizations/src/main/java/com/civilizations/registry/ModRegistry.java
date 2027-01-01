package com.civilizations.registry;

import com.civilizations.Civilizations;
import com.civilizations.ender.EndermanElder;
import com.civilizations.item.AddItemModifier;
import com.civilizations.item.LoreItem;
import com.civilizations.item.MemoryPearlItem;
import com.civilizations.trade.TradeMenu;
import com.mojang.serialization.Codec;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.ForgeTier;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModRegistry {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Civilizations.MOD_ID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Civilizations.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Civilizations.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, Civilizations.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Civilizations.MOD_ID);
    private static final DeferredRegister<Codec<? extends IGlobalLootModifier>> LOOT =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Civilizations.MOD_ID);

    /** Gold with the strength of diamond, repaired with gold. */
    private static final Tier GILDED = new ForgeTier(3, 1400, 10.0F, 3.5F, 22, BlockTags.NEEDS_DIAMOND_TOOL,
            () -> Ingredient.of(Items.GOLD_INGOT));

    public static final RegistryObject<EntityType<EndermanElder>> ENDERMAN_ELDER = ENTITIES.register("enderman_elder",
            () -> EntityType.Builder.<EndermanElder>of(EndermanElder::new, MobCategory.MONSTER)
                    .sized(0.6F * EndermanElder.SCALE, 2.9F * EndermanElder.SCALE).clientTrackingRange(8)
                    .build(Civilizations.id("enderman_elder").toString()));

    public static final RegistryObject<Item> GILDED_WAR_BLADE = ITEMS.register("gilded_war_blade",
            () -> new SwordItem(GILDED, 4, -2.4F, new Item.Properties().rarity(Rarity.RARE).fireResistant()));
    public static final RegistryObject<Item> GILDED_PICKAXE = ITEMS.register("gilded_pickaxe",
            () -> new PickaxeItem(GILDED, 1, -2.8F, new Item.Properties().rarity(Rarity.RARE).fireResistant()));
    public static final RegistryObject<Item> BASTION_CREST = ITEMS.register("bastion_crest",
            () -> new LoreItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant(), 4.0));
    public static final RegistryObject<Item> MEMORY_PEARL = ITEMS.register("memory_pearl",
            () -> new MemoryPearlItem(new Item.Properties().durability(24).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> ANCIENT_RELIC = ITEMS.register("ancient_relic",
            () -> new LoreItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON), 0.0));
    public static final RegistryObject<Block> STARLIT_LANTERN = BLOCKS.register("starlit_lantern",
            () -> new LanternBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(2.0F)
                    .sound(SoundType.LANTERN).lightLevel(state -> 14).noOcclusion().forceSolidOn()));
    public static final RegistryObject<Item> STARLIT_LANTERN_ITEM = ITEMS.register("starlit_lantern",
            () -> new BlockItem(STARLIT_LANTERN.get(), new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> ELDER_SPAWN_EGG = ITEMS.register("enderman_elder_spawn_egg",
            () -> new ForgeSpawnEggItem(ENDERMAN_ELDER, 0x1B1026, 0xC77DFF, new Item.Properties()));

    public static final RegistryObject<MenuType<TradeMenu>> TRADE_MENU = MENUS.register("trade",
            () -> IForgeMenuType.create(TradeMenu::new));

    static {
        LOOT.register("add_item", AddItemModifier.CODEC);
        TABS.register("main", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.civilizations"))
                .icon(() -> BASTION_CREST.get().getDefaultInstance())
                .displayItems((parameters, output) -> ITEMS.getEntries().forEach(item -> output.accept(item.get()))).build());
    }

    private ModRegistry() {
    }

    public static void register(IEventBus bus) {
        com.civilizations.ender.EnderVoices.register(bus);
        ITEMS.register(bus);
        BLOCKS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        TABS.register(bus);
        LOOT.register(bus);
        bus.addListener((EntityAttributeCreationEvent event) ->
                event.put(ENDERMAN_ELDER.get(), EndermanElder.attributes().build()));
        bus.addListener((SpawnPlacementRegisterEvent event) -> event.register(ENDERMAN_ELDER.get(),
                SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, EndermanElder::canSpawn,
                SpawnPlacementRegisterEvent.Operation.REPLACE));
    }
}
