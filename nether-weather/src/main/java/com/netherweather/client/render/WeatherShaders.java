package com.netherweather.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.netherweather.NetherWeather;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.util.function.Consumer;

/** The mod's own core shaders. Vanilla shaders are not replaced. */
@Mod.EventBusSubscriber(modid = NetherWeather.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WeatherShaders {
    static ShaderInstance volumetric;
    static ShaderInstance composite;
    static ShaderInstance denoise;
    static ShaderInstance surface;
    static ShaderInstance particle;

    private WeatherShaders() {
    }

    @SubscribeEvent
    public static void register(RegisterShadersEvent event) {
        load(event, "volumetric", DefaultVertexFormat.POSITION, shader -> volumetric = shader);
        load(event, "denoise", DefaultVertexFormat.POSITION, shader -> denoise = shader);
        load(event, "composite", DefaultVertexFormat.POSITION, shader -> composite = shader);
        load(event, "surface", DefaultVertexFormat.POSITION, shader -> surface = shader);
        load(event, "weather_particle", DefaultVertexFormat.POSITION_TEX_COLOR, shader -> particle = shader);
    }

    /** A graphics driver that rejects a shader costs the effect, not the game: the renderer skips missing shaders. */
    private static void load(RegisterShadersEvent event, String name, VertexFormat format,
                             Consumer<ShaderInstance> target) {
        target.accept(null);
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), NetherWeather.id(name), format), target);
        } catch (IOException e) {
            NetherWeather.LOGGER.error("Shader {} is not available, its effect is turned off", name, e);
        }
    }
}
