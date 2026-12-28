package com.realisticlife.registry;

import com.realisticlife.RealisticLife;
import com.realisticlife.clothing.ClothingMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, RealisticLife.MOD_ID);
    public static final RegistryObject<MenuType<ClothingMenu>> CLOTHING = MENUS.register("clothing", () ->
            IForgeMenuType.create((id, inventory, data) -> new ClothingMenu(id, inventory)));

    private ModMenus() {
    }
}
