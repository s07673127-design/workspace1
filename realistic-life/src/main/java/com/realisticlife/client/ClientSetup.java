package com.realisticlife.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.realisticlife.RealisticLife;
import com.realisticlife.clothing.ClothingItem;
import com.realisticlife.clothing.Contamination;
import com.realisticlife.registry.ModFluids;
import com.realisticlife.registry.ModItems;
import com.realisticlife.registry.ModMenus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.registries.RegistryObject;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = RealisticLife.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private static final String CATEGORY = "key.categories.realisticlife";
    public static final KeyMapping TOILET_KEY = new KeyMapping("key.realisticlife.toilet", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY);
    public static final KeyMapping CLOTHING_KEY = new KeyMapping("key.realisticlife.clothing", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, CATEGORY);

    public static final KeyMapping CAMERA_KEY = new KeyMapping("key.realisticlife.camera", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);

    private ClientSetup() {
    }

    @SubscribeEvent
    public static void onSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(ModMenus.CLOTHING.get(), ClothingScreen::new);
            ItemBlockRenderTypes.setRenderLayer(ModFluids.SOURCE.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(ModFluids.FLOWING.get(), RenderType.translucent());
            for (RegistryObject<ClothingItem> item : ModItems.CLOTHING) {
                ItemProperties.register(item.get(), RealisticLife.id("stage"), (stack, level, entity, seed) ->
                        Contamination.stage(stack) / (float) Contamination.RUINED);
            }
        });
    }

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(TOILET_KEY);
        event.register(CLOTHING_KEY);
        event.register(CAMERA_KEY);
    }

    /** Above the air bar, below which Tough As Nails draws its thirst. */
    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.AIR_LEVEL.id(), "needs", NeedsOverlay::render);
    }

    @SubscribeEvent
    public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> DirtyOutfits.clear());
    }

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            PlayerRenderer renderer = event.getSkin(skin);
            if (renderer != null) {
                renderer.layers.replaceAll(layer -> layer instanceof forge.net.conczin.mca.client.render.layer.ClothingLayer
                        ? new McaOutfitLayer(renderer, layer) : layer);
                McaOutfitLayer outfits = null;
                for (var layer : renderer.layers) {
                    if (layer instanceof McaOutfitLayer found) {
                        outfits = found;
                    }
                }
                renderer.addLayer(new ClothingLayer(renderer, skin.equals("slim"), outfits));
            }
        }
    }
}
