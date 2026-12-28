package com.endcataclysm.client.render;

import com.endcataclysm.EndCataclysm;
import com.endcataclysm.client.ClientEventState;
import com.endcataclysm.config.ClientConfig;
import com.endcataclysm.event.ActiveEndEvent;
import com.endcataclysm.event.EndEventType;
import com.endcataclysm.event.SupernovaTimeline;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Lights up the finished picture. Raising the exposure by blending brightens the entire End for the price of a few
 * full-screen quads, without shaders or changes to the light engine, and thus works alongside other render mods.
 */
public final class ScreenEffects {
    private static final ResourceLocation GLOW = EndCataclysm.id("textures/environment/glow.png");
    private static final Matrix4f IDENTITY = new Matrix4f();

    /** 1 with a clear view of the star, 0 when something is in the way. */
    private static float starVisibility;
    private static float previousStarVisibility;
    private static boolean starInView;

    private ScreenEffects() {
    }

    public static void tick(Minecraft minecraft, ClientLevel level) {
        ActiveEndEvent event = ClientEventState.event(EndEventType.SUPERNOVA);
        if (event == null || minecraft.player == null) {
            starVisibility = previousStarVisibility = 0.0F;
            return;
        }
        if (ClientEventState.ticks() % 4 == 0) {
            Vec3 eye = minecraft.gameRenderer.getMainCamera().getPosition();
            Vector3f star = SkyEffects.starDirection(event.seed());
            starInView = level.clip(new ClipContext(eye, eye.add(star.x * 80.0, star.y * 80.0, star.z * 80.0),
                    ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, minecraft.player)).getType() == HitResult.Type.MISS;
        }
        previousStarVisibility = starVisibility;
        starVisibility += ((starInView ? 1.0F : 0.0F) - starVisibility) * 0.2F;
    }

    public static void render(PoseStack poseStack, float partialTick) {
        float exposure = LightningRenderer.skyFlash(partialTick) * 0.45F;
        float veil = 0.0F;

        ActiveEndEvent event = ClientEventState.event(EndEventType.SUPERNOVA);
        if (event != null) {
            float strength = ClientEventState.intensity(EndEventType.SUPERNOVA, partialTick);
            float brightness = ClientConfig.SUPERNOVA_BRIGHTNESS.get().floatValue() * strength;
            float progress = ClientEventState.progress(EndEventType.SUPERNOVA, partialTick);
            float sinceBlast = ClientEventState.age(EndEventType.SUPERNOVA, partialTick)
                    - SupernovaTimeline.blastTick(event.duration());
            float visibility = Mth.lerp(partialTick, previousStarVisibility, starVisibility);
            float open = 0.35F + 0.65F * visibility;
            float flash = SupernovaTimeline.flash(sinceBlast);
            if (ClientConfig.REDUCE_FLASHES.get()) {
                flash = 0.22F * SupernovaTimeline.ramp(sinceBlast, 0.0F, 40.0F)
                        * (1.0F - SupernovaTimeline.ramp(sinceBlast, 60.0F, 200.0F));
            }
            exposure += (SupernovaTimeline.skyGlow(progress) * 0.9F + flash * 2.6F) * brightness * open;
            veil = Math.min(0.94F, flash * flash * brightness * open);

            float bloom = brightness * visibility * SupernovaTimeline.starBrightness(progress)
                    * SupernovaTimeline.ramp(progress, SupernovaTimeline.FORMATION_START, SupernovaTimeline.BLAST);
            if (bloom > 0.01F) {
                renderBloom(poseStack, event, progress, bloom);
            }
        }
        if (exposure > 0.004F || veil > 0.004F) {
            renderFullScreen(exposure, veil);
        }
    }

    /** Light spilling over the silhouettes in front of the star, like overexposure in a lens. */
    private static void renderBloom(PoseStack poseStack, ActiveEndEvent event, float progress, float light) {
        RenderUtil.beginEffects();
        RenderSystem.disableDepthTest();
        RenderUtil.screenBlend();
        BufferBuilder builder = RenderUtil.beginTextured(GLOW);
        RenderUtil.skySprite(builder, poseStack.last().pose(), SkyEffects.starDirection(event.seed()), 90.0F,
                SupernovaTimeline.starRadius(progress) * 4.5F, 0.0F, 0.34F * light, 0.17F * light, 0.42F * light);
        RenderUtil.draw(builder);
        RenderUtil.endEffects();
    }

    private static void renderFullScreen(float exposure, float veil) {
        PoseStack modelView = RenderSystem.getModelViewStack();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(IDENTITY, VertexSorting.ORTHOGRAPHIC_Z);
        modelView.pushPose();
        modelView.setIdentity();
        RenderSystem.applyModelViewMatrix();
        RenderUtil.beginEffects();
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();

        // target = target * (1 + colour); one pass can at most double the brightness.
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.DST_COLOR, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
        float gain = 1.0F + Math.min(exposure, 3.0F);
        while (gain > 1.004F) {
            float step = Math.min(gain, 2.0F);
            fill(0.92F * (step - 1.0F), 0.80F * (step - 1.0F), step - 1.0F);
            gain /= step;
        }
        if (veil > 0.004F) {
            RenderUtil.screenBlend();
            fill(0.98F * veil, 0.90F * veil, veil);
        }

        RenderUtil.endEffects();
        modelView.popPose();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.restoreProjectionMatrix();
    }

    private static void fill(float r, float g, float b) {
        BufferBuilder builder = RenderUtil.beginColored();
        builder.vertex(-1.0, -1.0, 0.0).color(r, g, b, 1.0F).endVertex();
        builder.vertex(1.0, -1.0, 0.0).color(r, g, b, 1.0F).endVertex();
        builder.vertex(1.0, 1.0, 0.0).color(r, g, b, 1.0F).endVertex();
        builder.vertex(-1.0, 1.0, 0.0).color(r, g, b, 1.0F).endVertex();
        RenderUtil.draw(builder);
    }
}
