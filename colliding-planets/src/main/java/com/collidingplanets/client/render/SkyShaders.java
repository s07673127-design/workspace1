package com.collidingplanets.client.render;

import com.collidingplanets.CollidingPlanets;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.util.function.Consumer;

/** The mod's own core shaders. Vanilla shaders are not replaced. */
@Mod.EventBusSubscriber(modid = CollidingPlanets.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
final class SkyShaders {
    static ShaderInstance planets;
    static ShaderInstance cosmos;
    static ShaderInstance warp;
    static ShaderInstance finale;
    static ShaderInstance grand;
    static ShaderInstance layer;
    static ShaderInstance orb;
    static ShaderInstance eclipse;
    static ShaderInstance streak;

    private SkyShaders() {
    }

    @SubscribeEvent
    public static void register(RegisterShadersEvent event) {
        load(event, "planets", DefaultVertexFormat.POSITION, s -> planets = s);
        load(event, "cosmos", DefaultVertexFormat.POSITION, s -> cosmos = s);
        load(event, "warp", DefaultVertexFormat.POSITION, s -> warp = s);
        load(event, "finale", DefaultVertexFormat.POSITION, s -> finale = s);
        load(event, "grand", DefaultVertexFormat.POSITION, s -> grand = s);
        load(event, "layer", DefaultVertexFormat.POSITION, s -> layer = s);
        load(event, "orb", DefaultVertexFormat.POSITION_TEX_COLOR, s -> orb = s);
        load(event, "eclipse", DefaultVertexFormat.POSITION_TEX_COLOR, s -> eclipse = s);
        load(event, "streak", DefaultVertexFormat.POSITION_TEX_COLOR, s -> streak = s);
    }

    /** A graphics driver that rejects a shader costs the effect, not the game: the renderer skips missing shaders. */
    private static void load(RegisterShadersEvent event, String name, VertexFormat format, Consumer<ShaderInstance> target) {
        target.accept(null);
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), CollidingPlanets.id(name), format), target);
        } catch (IOException e) {
            CollidingPlanets.LOGGER.error("Shader {} is not available, its effect is turned off", name, e);
        }
    }
}
