package com.netherweather.client;

import com.netherweather.NetherWeather;
import com.netherweather.client.render.FogController;
import com.netherweather.client.render.WeatherRenderer;
import com.netherweather.config.ClientConfig;
import com.netherweather.config.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Locale;

@Mod.EventBusSubscriber(modid = NetherWeather.MOD_ID, value = Dist.CLIENT)
public final class ClientWeatherHandler {
    private ClientWeatherHandler() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            ClientWeather.get().tick(Minecraft.getInstance());
        }
    }

    /** Lowest priority: fog set by other mods is blended instead of replaced. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (ClientWeather.get().isActive()) {
            FogController.color(event);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (ClientWeather.get().isActive()) {
            FogController.distance(event);
        }
    }

    @SubscribeEvent
    public static void onRenderStage(RenderLevelStageEvent event) {
        if (!ClientWeather.get().isActive()) {
            return;
        }
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            WeatherRenderer.renderPasses(event.getPoseStack(), event.getProjectionMatrix(), event.getCamera(),
                    event.getPartialTick());
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            WeatherRenderer.renderParticles(event.getPoseStack(), event.getCamera(), event.getPartialTick());
        }
    }

    /** {@code /netherweathergraphics <preset>} changes the quality without leaving the game. */
    @SubscribeEvent
    public static void onRegisterCommands(RegisterClientCommandsEvent event) {
        var command = Commands.literal("netherweathergraphics");
        for (GraphicsPreset preset : GraphicsPreset.values()) {
            String name = preset.name().toLowerCase(Locale.ROOT);
            command.then(Commands.literal(name).executes(ctx -> {
                ClientConfig.PRESET.set(preset);
                ClientConfig.PRESET.save();
                ctx.getSource().sendSuccess(() -> Component.translatable("commands.netherweather.graphics", name), false);
                return 1;
            }));
        }
        event.getDispatcher().register(command);
    }
}
