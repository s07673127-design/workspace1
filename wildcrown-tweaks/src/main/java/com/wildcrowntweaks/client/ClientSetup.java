package com.wildcrowntweaks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.wildcrowntweaks.WildcrownTweaks;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = WildcrownTweaks.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientSetup {
    private ClientSetup() {
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WildcrownTweaks.BABY_CREEPER.get(), BabyRenderer::new);
    }

    /** The pictures of the items may have changed. */
    @SubscribeEvent
    public static void onReload(net.minecraftforge.client.event.RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager -> Relief.forget());
    }

    private static final class BabyRenderer extends CreeperRenderer {
        private BabyRenderer(EntityRendererProvider.Context context) {
            super(context);
            shadowRadius *= 0.5F;
        }

        @Override
        protected void scale(Creeper creeper, PoseStack pose, float partialTick) {
            super.scale(creeper, pose, partialTick);
            pose.scale(0.5F, 0.5F, 0.5F);
        }
    }
}
