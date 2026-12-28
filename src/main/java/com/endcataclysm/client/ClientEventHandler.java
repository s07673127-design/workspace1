package com.endcataclysm.client;

import com.endcataclysm.EndCataclysm;
import com.endcataclysm.client.particle.ParticleSpawner;
import com.endcataclysm.client.render.FogEffects;
import com.endcataclysm.client.render.LightningRenderer;
import com.endcataclysm.client.render.QuakeWaveRenderer;
import com.endcataclysm.client.render.RenderUtil;
import com.endcataclysm.client.render.ScreenEffects;
import com.endcataclysm.client.render.SkyEffects;
import com.endcataclysm.client.sound.SoundDirector;
import com.endcataclysm.event.EndEventManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** The only place where client effects are hooked into the game. Everything is skipped while no event is running. */
@Mod.EventBusSubscriber(modid = EndCataclysm.MOD_ID, value = Dist.CLIENT)
public final class ClientEventHandler {
    private static final Matrix4f CAMERA_POSE = new Matrix4f();

    private ClientEventHandler() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        ClientEventState.bindLevel(level);
        if (level != null && minecraft.player != null && !minecraft.isPaused() && !ClientEventState.isIdle()) {
            ClientEventState.tick(level);
            ScreenEffects.tick(minecraft, level);
            LightningRenderer.tick();
            QuakeWaveRenderer.tick(minecraft, level);
            ParticleSpawner.tick(minecraft, level);
        }
        SoundDirector.tick(minecraft);
    }

    /** Lowest priority, so fog colours set by other mods (BetterEnd biomes, ...) are blended instead of replaced. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (isActive()) {
            FogEffects.applyColor(event);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (isActive()) {
            FogEffects.applyDistance(event);
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (isActive()) {
            CameraShake.apply(event);
        }
    }

    @SubscribeEvent
    public static void onRenderStage(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_SKY) {
            if (isActive()) {
                SkyEffects.render(event.getPoseStack(), event.getPartialTick(), event.getCamera());
            }
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            CAMERA_POSE.set(event.getPoseStack().last().pose());
            if (isActive()) {
                RenderUtil.onMainTarget(() -> {
                    QuakeWaveRenderer.render(CAMERA_POSE, event.getPartialTick(), event.getCamera());
                    LightningRenderer.render(CAMERA_POSE, event.getPartialTick(), event.getCamera());
                });
            }
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_LEVEL && isActive()) {
            // The pose stack of this stage holds the projection instead of the camera rotation, hence the pose kept
            // from earlier in the same frame.
            ScreenEffects.render(CAMERA_POSE, event.getPartialTick());
        }
    }

    private static boolean isActive() {
        ClientLevel level = Minecraft.getInstance().level;
        return !ClientEventState.isIdle() && level != null && EndEventManager.isEnd(level);
    }
}
