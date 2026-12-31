package com.deadlywildlife.client;

import com.deadlywildlife.DeadlyWildlife;
import com.deadlywildlife.Species;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DeadlyWildlife.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        for (Species species : Species.ALL) {
            event.registerLayerDefinition(AnimalRenderer.layer(species), () -> AnimalModel.load(species));
        }
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        for (Species species : Species.ALL) {
            event.registerEntityRenderer(DeadlyWildlife.TYPES.get(species.id).get(), context -> new AnimalRenderer(context, species));
        }
    }
}
