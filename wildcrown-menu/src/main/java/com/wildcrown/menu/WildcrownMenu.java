package com.wildcrown.menu;

import java.nio.file.Path;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.resource.PathPackResources;

/** The pictures of the main menu as a resource pack that is always on top and cannot be switched off. */
@Mod(WildcrownMenu.MOD_ID)
public final class WildcrownMenu {
    public static final String MOD_ID = "wildcrownmenu";

    public WildcrownMenu() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(WildcrownMenu::addPack);
    }

    private static void addPack(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) {
            return;
        }
        Path root = ModList.get().getModFileById(MOD_ID).getFile().findResource("menu_pack");
        Pack.ResourcesSupplier resources = id -> new PathPackResources(id, true, root);
        Pack.Info info = Pack.readPackInfo(MOD_ID, resources);
        if (info == null) {
            throw new IllegalStateException("The pictures of the menu are missing in the mod file");
        }
        event.addRepositorySource(packs -> packs.accept(Pack.create(MOD_ID, Component.literal("Wildcrown Menu"), true, resources, info,
                PackType.CLIENT_RESOURCES, Pack.Position.TOP, true, PackSource.BUILT_IN)));
    }
}
