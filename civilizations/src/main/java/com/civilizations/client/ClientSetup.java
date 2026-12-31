package com.civilizations.client;

import com.civilizations.Civilizations;
import com.civilizations.registry.ModRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.entity.EndermanRenderer;
import net.minecraft.client.renderer.entity.PiglinRenderer;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = Civilizations.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    static final KeyMapping OPEN_REPUTATION = new KeyMapping("key.civilizations.reputation", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.civilizations");

    private ClientSetup() {
    }

    @SubscribeEvent
    public static void onSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> MenuScreens.register(ModRegistry.TRADE_MENU.get(), TradeScreen::new));
    }

    @SubscribeEvent
    public static void onKeys(RegisterKeyMappingsEvent event) {
        event.register(OPEN_REPUTATION);
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModRegistry.ENDERMAN_ELDER.get(), ElderRenderer::new);
    }

    @SubscribeEvent
    public static void onLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(EnderWomanModel.FIGURE, EnderWomanModel::figure);
        event.registerLayerDefinition(EnderWomanModel.HAIR, EnderWomanModel::hair);
    }

    @SubscribeEvent
    public static void onLayers(EntityRenderersEvent.AddLayers event) {
        // Other mods may have replaced a renderer; then their look is left alone.
        Object piglin = event.getRenderer(EntityType.PIGLIN);
        if (piglin instanceof PiglinRenderer renderer) {
            renderer.addLayer(new CitizenLayer<>(renderer, null));
        }
        Object enderman = event.getRenderer(EntityType.ENDERMAN);
        if (enderman instanceof EndermanRenderer renderer) {
            renderer.addLayer(new CitizenLayer<>(renderer, new EnderWomanModel(event.getEntityModels().bakeLayer(EnderWomanModel.FIGURE),
                    event.getEntityModels().bakeLayer(EnderWomanModel.HAIR))));
        }
    }

    @SubscribeEvent
    public static void onReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> CitizenLayer.clearCache());
    }

    @Mod.EventBusSubscriber(modid = Civilizations.MOD_ID, value = Dist.CLIENT)
    public static final class Keys {
        private Keys() {
        }

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            Minecraft minecraft = Minecraft.getInstance();
            if (event.phase == TickEvent.Phase.END && minecraft.player != null) {
                while (OPEN_REPUTATION.consumeClick()) {
                    minecraft.setScreen(new ReputationScreen());
                }
            }
        }
    }
}
