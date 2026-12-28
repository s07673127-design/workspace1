package com.enderguardian.client;

import com.enderguardian.EnderGuardian;
import com.enderguardian.config.ClientConfig;
import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.GuardianDragon;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/** Shows a rescue from outside. Only single frames are changed, the perspective setting of the player is never written. */
@Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID, value = Dist.CLIENT)
final class RescueCamera {
    private static final float BLEND = 0.07F;

    @Nullable
    private static GuardianDragon dragon;
    private static float weight;
    private static float weightBefore;
    private static float orbit;
    private static boolean held;

    private RescueCamera() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        weightBefore = weight;
        if (player == null) {
            dragon = null;
            weight = weightBefore = 0.0F;
            held = false;
            return;
        }
        if (player.getVehicle() instanceof GuardianDragon carrier) {
            if (!held) {
                orbit = carrier.getYRot() + 55.0F;
                // The hint how to dismount would be wrong here.
                Minecraft.getInstance().gui.setOverlayMessage(Component.empty(), false);
            }
            dragon = carrier;
            held = true;
        }
        // The scene lasts until she has looked at the player.
        boolean running = dragon != null && !dragon.isRemoved() && ClientConfig.RESCUE_CAMERA.get()
                && (player.getVehicle() == dragon || held && dragon.action() == DragonAction.GAZE);
        if (!running) {
            held = false;
        }
        orbit += 0.35F;
        weight = Mth.clamp(weight + (running ? BLEND : -BLEND), 0.0F, 1.0F);
        if (weight == 0.0F && !running) {
            dragon = null;
        }
    }

    private static float smooth(float partialTick) {
        float value = Mth.lerp(partialTick, weightBefore, weight);
        return value * value * (3.0F - 2.0F * value);
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        LocalPlayer player = Minecraft.getInstance().player;
        float partialTick = (float) event.getPartialTick();
        float blend = smooth(partialTick);
        if (dragon == null || player == null || blend <= 0.0F || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            return;
        }
        Vec3 feet = player.getPosition(partialTick);
        Vec3 middle = feet.lerp(dragon.getPosition(partialTick), 0.45).add(0.0, 2.2, 0.0);
        double angle = Math.toRadians(orbit + partialTick * 0.35F);
        double distance = player.getVehicle() == dragon ? 14.0 : 9.5;
        Vec3 wanted = middle.add(-Math.sin(angle) * distance, 2.6, Math.cos(angle) * distance);
        HitResult hit = player.level().clip(new ClipContext(middle, wanted, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.MISS) {
            wanted = hit.getLocation().lerp(middle, 0.08);
        }
        Camera camera = event.getCamera();
        Vec3 eyes = player.getEyePosition(partialTick);
        Vec3 position = eyes.lerp(wanted, blend);
        Vec3 look = middle.subtract(position);
        float yaw = (float) Math.toDegrees(Mth.atan2(-look.x, look.z));
        float pitch = (float) -Math.toDegrees(Mth.atan2(look.y, look.horizontalDistance()));
        camera.setPosition(position.x, position.y, position.z);
        camera.detached = position.distanceTo(eyes) > 1.0;
        event.setYaw(event.getYaw() + Mth.wrapDegrees(yaw - event.getYaw()) * blend);
        event.setPitch(Mth.lerp(blend, event.getPitch(), pitch));
        event.setRoll(0.0F);
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        if (weight > 0.0F) {
            event.setCanceled(true);
        }
    }

    /** Two dark bars, as in a film. */
    static void renderBars(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        int bar = Math.round(height * 0.09F * smooth(partialTick));
        if (bar > 0) {
            graphics.fill(0, 0, width, bar, 0xFF000000);
            graphics.fill(0, height - bar, width, height, 0xFF000000);
        }
    }
}
