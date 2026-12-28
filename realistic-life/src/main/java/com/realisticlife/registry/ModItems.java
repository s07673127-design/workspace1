package com.realisticlife.registry;

import com.realisticlife.RealisticLife;
import com.realisticlife.clothing.ClothingItem;
import com.realisticlife.clothing.ClothingType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, RealisticLife.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RealisticLife.MOD_ID);

    public static final RegistryObject<ClothingItem> SHIRT = clothing("medieval_shirt", ClothingType.SHIRT);
    public static final RegistryObject<ClothingItem> TROUSERS = clothing("medieval_trousers", ClothingType.TROUSERS);
    public static final RegistryObject<ClothingItem> UNDERPANTS = clothing("medieval_underpants", ClothingType.UNDERWEAR);
    public static final RegistryObject<ClothingItem> BRA = clothing("medieval_bra", ClothingType.BRA);
    public static final RegistryObject<ClothingItem> BIKINI_TOP = bikini("bikini_top", ClothingType.BRA);
    public static final RegistryObject<ClothingItem> BIKINI_BOTTOM = bikini("bikini_bottom", ClothingType.UNDERWEAR);
    public static final List<RegistryObject<ClothingItem>> CLOTHING =
            List.of(SHIRT, TROUSERS, UNDERPANTS, BRA, BIKINI_TOP, BIKINI_BOTTOM);

    public static final RegistryObject<Item> WASTE =
            ITEMS.register("waste", () -> new BlockItem(ModBlocks.WASTE.get(), new Item.Properties().fireResistant()));
    public static final RegistryObject<Item> WASHING_TUB = ITEMS.register("washing_tub", () ->
            new BlockItem(ModBlocks.WASHING_TUB.get(), new Item.Properties()));
    public static final RegistryObject<Item> PRIVY = ITEMS.register("privy", () ->
            new BlockItem(ModBlocks.PRIVY.get(), new Item.Properties()));

    static {
        TABS.register("main", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.realisticlife"))
                .icon(() -> SHIRT.get().getDefaultInstance())
                .displayItems((parameters, output) -> ITEMS.getEntries().forEach(item -> output.accept(item.get())))
                .build());
    }

    private ModItems() {
    }

    private static RegistryObject<ClothingItem> clothing(String name, ClothingType type) {
        return ITEMS.register(name, () -> new ClothingItem(type, type.id(), false, new Item.Properties()));
    }

    /** Only for adult female characters. */
    private static RegistryObject<ClothingItem> bikini(String name, ClothingType type) {
        return ITEMS.register(name, () -> new ClothingItem(type, name, true, new Item.Properties()));
    }
}
