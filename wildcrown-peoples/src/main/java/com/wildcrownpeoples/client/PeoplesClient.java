package com.wildcrownpeoples.client;

import com.wildcrownpeoples.People;
import com.wildcrownpeoples.WildcrownPeoples;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = WildcrownPeoples.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PeoplesClient {
    private PeoplesClient() {
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        for (People people : People.values()) {
            event.registerEntityRenderer(WildcrownPeoples.TYPES.get(people).get(), context -> new MemberRenderer(context, people));
        }
    }
}
