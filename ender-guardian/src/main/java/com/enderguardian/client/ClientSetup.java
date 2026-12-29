package com.enderguardian.client;

import com.enderguardian.EnderGuardian;
import com.enderguardian.client.model.DragonMesh;
import com.enderguardian.client.model.DragonModel;
import com.enderguardian.network.GuardianNetwork;
import com.enderguardian.registry.ModRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientSetup {
    private static final String CATEGORY = "key.categories.enderguardian";
    static final KeyMapping TALK = new KeyMapping("key.enderguardian.talk", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);
    static final KeyMapping JOURNAL = new KeyMapping("key.enderguardian.journal", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, CATEGORY);

    private ClientSetup() {
    }

    @SubscribeEvent
    public static void onKeys(RegisterKeyMappingsEvent event) {
        event.register(TALK);
        event.register(JOURNAL);
    }

    @SubscribeEvent
    public static void onLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(DragonModel.LAYER, DragonMesh::create);
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModRegistry.GUARDIAN_DRAGON.get(), GuardianDragonRenderer::new);
        event.registerEntityRenderer(EntityType.ENDER_DRAGON, BossDragonRenderer::new);
    }

    @SubscribeEvent
    public static void onReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) VoicePlayer::reload);
    }

    @SubscribeEvent
    public static void onOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("subtitles", VoicePlayer::renderSubtitles);
        event.registerBelow(VanillaGuiOverlay.HOTBAR.id(), "teleport_flash", FirstPersonScene::renderFlash);
    }

    @Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID, value = Dist.CLIENT)
    public static final class Keys {
        private Keys() {
        }

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            Minecraft minecraft = Minecraft.getInstance();
            if (event.phase != TickEvent.Phase.END || minecraft.player == null) {
                return;
            }
            while (TALK.consumeClick()) {
                if (minecraft.screen == null) {
                    GuardianNetwork.talkKey();
                }
            }
            while (JOURNAL.consumeClick()) {
                if (minecraft.screen == null) {
                    minecraft.setScreen(new JournalScreen());
                }
            }
        }
    }
}
