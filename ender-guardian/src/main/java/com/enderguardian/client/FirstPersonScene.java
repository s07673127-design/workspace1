package com.enderguardian.client;

import com.enderguardian.EnderGuardian;
import com.enderguardian.config.ClientConfig;
import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.GuardianDragon;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/** Healing and rescue through the eyes of the player: the view turns to her, and stays in the first person. */
@Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID, value = Dist.CLIENT)
final class FirstPersonScene {
    private static final double REACH = 40.0;
    private static final double RIDER_ZOOM = 15.0;
    private static final int LOOK_AT_HER = 60;
    private static final float FADE = 0.07F;

    @Nullable
    private static CameraType before;
    @Nullable
    private static Vec3 lastHeld;
    private static boolean running;
    private static float flash;
    private static float flashBefore;
    private static float dark;
    private static float darkBefore;
    private static int resting;

    private FirstPersonScene() {
    }

    /** The player lies down as in a bed, and it slowly gets dark. */
    private static void rest(@Nullable LocalPlayer player, @Nullable GuardianDragon dragon) {
        boolean sleeps = player != null && dragon != null && dragon.action().isNap() && player.getVehicle() == dragon;
        darkBefore = dark;
        dark = Mth.clamp(dark + (sleeps && resting > LOOK_AT_HER * 2 ? 0.006F : -0.05F), 0.0F, 0.78F);
        if (sleeps) {
            if (resting++ == 0) {
                player.setForcedPose(Pose.SLEEPING);
            }
        } else if (resting > 0) {
            resting = 0;
            if (player != null) {
                player.setForcedPose(null);
            }
        }
    }

    @Nullable
    private static GuardianDragon dragonOf(LocalPlayer player) {
        if (player.getVehicle() instanceof GuardianDragon carrier) {
            return carrier.action() == DragonAction.RIDE ? null : carrier;
        }
        for (GuardianDragon dragon : player.level().getEntitiesOfClass(GuardianDragon.class, player.getBoundingBox().inflate(REACH))) {
            DragonAction action = dragon.action();
            if (dragon.lookTarget() == player && (action.isHealing() || action == DragonAction.FEED || action == DragonAction.GAZE || action == DragonAction.REACH)) {
                return dragon;
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        flashBefore = flash;
        flash = Math.max(0.0F, flash - FADE);
        GuardianDragon dragon = player == null || !player.isAlive() ? null : dragonOf(player);
        watchTeleport(player, dragon);
        rest(player, dragon);
        // Whoever feeds her only turns to her and may keep the view from behind.
        boolean feeds = dragon != null && dragon.action() == DragonAction.FEED;
        boolean run = dragon != null && !feeds && ClientConfig.FIRST_PERSON.get();
        if (run != running) {
            running = run;
            if (run) {
                before = minecraft.options.getCameraType();
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            } else if (before != null) {
                minecraft.options.setCameraType(before);
                before = null;
            }
        }
        // Under her wing the player may look around.
        if (feeds || run && resting < LOOK_AT_HER) {
            turn(player, target(player, dragon), dragon.action().isHealing() ? 0.16F : 0.22F);
        }
    }

    /** Held: her chest and both front limbs, with her head above. Otherwise her face. */
    private static Vec3 target(LocalPlayer player, GuardianDragon dragon) {
        if (player.getVehicle() == dragon) {
            Vec3 forward = Vec3.directionFromRotation(0.0F, dragon.getYRot());
            return switch (dragon.action()) {
                case PLAY, PLAY_LICK, DOLL_SWING, DOLL_TOSS, HUG, SCOLD -> dragon.position().add(forward.scale(2.0)).add(0.0, 6.4, 0.0);
                case REST, CUDDLE -> dragon.position().add(forward.scale(5.0)).add(Vec3.directionFromRotation(0.0F, dragon.getYRot() + 90.0F).scale(3.5)).add(0.0, 1.0, 0.0);
                default -> dragon.position().add(0.0, 2.7, 0.0);
            };
        }
        return dragon.action() == DragonAction.REACH ? dragon.position().add(0.0, 3.0, 0.0) : dragon.face().add(0.0, dragon.action() == DragonAction.GAZE ? 1.3 : 0.5, 0.0);
    }

    private static void turn(LocalPlayer player, Vec3 target, float speed) {
        Vec3 to = target.subtract(player.getEyePosition());
        float yaw = (float) Math.toDegrees(Mth.atan2(-to.x, to.z));
        float pitch = (float) -Math.toDegrees(Mth.atan2(to.y, to.horizontalDistance()));
        player.setYRot(player.getYRot() + Mth.wrapDegrees(yaw - player.getYRot()) * speed);
        player.setXRot(Mth.clamp(player.getXRot() + (pitch - player.getXRot()) * speed, -90.0F, 90.0F));
    }

    private static void watchTeleport(@Nullable LocalPlayer player, @Nullable GuardianDragon dragon) {
        if (player == null || dragon == null || player.getVehicle() != dragon) {
            lastHeld = null;
            return;
        }
        if (lastHeld == null) {
            // The hint how to dismount would be wrong here.
            Minecraft.getInstance().gui.setOverlayMessage(Component.empty(), false);
        } else if (lastHeld.distanceToSqr(dragon.position()) > 100.0) {
            flash = flashBefore = 1.0F;
        }
        lastHeld = dragon.position();
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        if (running) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.getVehicle() instanceof GuardianDragon dragon && dragon.action() == DragonAction.RIDE && event.getCamera().isDetached()) {
            event.getCamera().move(4.0 - event.getCamera().getMaxZoom(RIDER_ZOOM), 1.5, 0.0);
        }
    }

    /** The blink of an eye between the void and the island. */
    static void renderFlash(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        float night = Mth.lerp(partialTick, darkBefore, dark);
        if (night > 0.0F) {
            graphics.fill(0, 0, width, height, Math.round(255.0F * night) << 24 | 0x06020C);
        }
        float strength = Mth.lerp(partialTick, flashBefore, flash);
        if (strength > 0.0F) {
            int alpha = Math.round(255.0F * Mth.clamp(strength * 1.3F, 0.0F, 1.0F));
            graphics.fill(0, 0, width, height, alpha << 24 | 0x2A0A48);
        }
    }
}
