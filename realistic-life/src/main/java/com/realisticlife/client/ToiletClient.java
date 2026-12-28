package com.realisticlife.client;

import com.realisticlife.RealisticLife;
import com.realisticlife.config.ClientConfig;
import com.realisticlife.life.PlayerLife;
import com.realisticlife.network.LifeNetwork;
import com.realisticlife.toilet.ToiletNeed;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/** Keys, movement lock, camera and pose offset during a toilet interaction of the local player. */
@Mod.EventBusSubscriber(modid = RealisticLife.MOD_ID, value = Dist.CLIENT)
public final class ToiletClient {
    private static final double CAMERA_DISTANCE = 3.2;
    private static final float TURN_SPEED = 4.0F;

    private static boolean wasActive;
    /** Largest turn of the head to each side of the body. */
    private static final float MAX_AIM = 80.0F;
    /** Direction of the body, and the view direction of the last frame. */
    private static float lockedYaw;
    private static float aimYaw;

    private ToiletClient() {
    }

    @Nullable
    private static PlayerLife running() {
        LocalPlayer player = Minecraft.getInstance().player;
        PlayerLife life = player == null || !player.isAlive() ? null : PlayerLife.get(player);
        return life == null || life.action() == null ? null : life;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (minecraft.player == null) {
            wasActive = false;
            return;
        }
        PlayerLife life = running();
        while (ClientSetup.TOILET_KEY.consumeClick()) {
            if (life != null) {
                LifeNetwork.sendToServer(new LifeNetwork.CancelToilet());
            } else if (minecraft.screen == null) {
                minecraft.setScreen(new ToiletScreen());
            }
        }
        while (ClientSetup.CAMERA_KEY.consumeClick()) {
            if (isCameraActive()) {
                ClientConfig.FIRST_PERSON.set(!ClientConfig.FIRST_PERSON.get());
                ClientConfig.FIRST_PERSON.save();
            }
        }
        while (ClientSetup.CLOTHING_KEY.consumeClick()) {
            if (minecraft.screen == null) {
                LifeNetwork.sendToServer(new LifeNetwork.OpenClothing());
            }
        }
        if (life != null && !wasActive) {
            lockedYaw = aimYaw = minecraft.player.getYRot();
            if (isCameraActive()) {
                minecraft.player.displayClientMessage(Component.translatable("message.realisticlife.controls",
                        ClientSetup.CAMERA_KEY.getTranslatedKeyMessage(), ClientSetup.TOILET_KEY.getTranslatedKeyMessage()), true);
            }
        }
        wasActive = life != null;
    }

    /** The clothing slots are also reachable from the normal inventory. */
    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof InventoryScreen screen) {
            event.addListener(Button.builder(Component.translatable("container.realisticlife.clothing"), button ->
                            LifeNetwork.sendToServer(new LifeNetwork.OpenClothing()))
                    .bounds(screen.width / 2 - 30, (screen.height - 166) / 2 - 18, 60, 16).build());
        }
    }

    /** Male characters aim with the mouse and turn with the left and right keys, nobody walks. Jump and sneak cancel. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onMovementInput(MovementInputUpdateEvent event) {
        PlayerLife life = running();
        if (life == null || event.getEntity() != Minecraft.getInstance().player) {
            return;
        }
        Input input = event.getInput();
        if (input.jumping || input.shiftKeyDown) {
            LifeNetwork.sendToServer(new LifeNetwork.CancelToilet());
        }
        if (life.action() == ToiletNeed.URINATION && !life.isFemale()) {
            float turn = (input.right ? TURN_SPEED : 0.0F) - (input.left ? TURN_SPEED : 0.0F);
            lockedYaw += turn;
            aimYaw += turn;
            event.getEntity().setYRot(event.getEntity().getYRot() + turn);
        }
        input.forwardImpulse = 0.0F;
        input.leftImpulse = 0.0F;
        input.up = input.down = input.left = input.right = false;
        input.jumping = false;
        input.shiftKeyDown = false;
        event.getEntity().setSprinting(false);
    }

    /**
     * The mouse aims with the head while the body stays where it is. Seen from the front, left and right are swapped,
     * so that the figure follows the hand.
     */
    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (event.phase == TickEvent.Phase.START && wasActive && player != null && running() != null) {
            float moved = Mth.wrapDegrees(player.getYRot() - aimYaw);
            boolean front = isCameraActive() && !ClientConfig.FIRST_PERSON.get();
            float offset = Mth.wrapDegrees(aimYaw + (front ? -moved : moved) - lockedYaw);
            aimYaw = lockedYaw + Mth.clamp(offset, -MAX_AIM, MAX_AIM);
            player.setYRot(aimYaw);
            player.yRotO = aimYaw;
            player.yHeadRot = player.yHeadRotO = aimYaw;
            player.yBodyRot = player.yBodyRotO = lockedYaw;
        }
    }

    // ---- camera ----------------------------------------------------------------------------------------------------

    /**
     * Moves the camera of this frame in front of the player. The perspective option is never written, therefore the
     * previous view returns by itself however the interaction ends.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!isCameraActive() || event.getCamera().getEntity() != player) {
            return;
        }
        Camera camera = event.getCamera();
        Vec3 feet = player.getPosition((float) event.getPartialTick());
        float scale = ToiletAnimation.scale(player);
        camera.detached = true;
        if (ClientConfig.FIRST_PERSON.get()) {
            // From the eyes of the posed figure, a little in front of the neck so that the own body does not cover the view.
            Vec3 eyes = feet.add(0.0, player.getEyeHeight() * scale - ToiletAnimation.drop(player, (float) event.getPartialTick()), 0.0)
                    .add(Vec3.directionFromRotation(0.0F, lockedYaw).scale(0.22 * scale));
            Vec3 neck = new Vec3(feet.x, eyes.y, feet.z);
            HitResult wall = player.level().clip(new ClipContext(neck, eyes, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
            Vec3 position = wall.getType() == HitResult.Type.MISS ? eyes : neck;
            camera.setPosition(position.x, position.y, position.z);
            event.setYaw(player.getYRot());
            event.setPitch(player.getXRot());
            event.setRoll(0.0F);
            return;
        }
        double height = 1.8 * scale;
        // Low and tilted slightly upwards, with the whole figure in view.
        Vec3 focus = feet.add(0.0, height * 0.46, 0.0);
        Vec3 wanted = feet.add(0.0, height * 0.34, 0.0)
                .add(Vec3.directionFromRotation(0.0F, lockedYaw).scale(CAMERA_DISTANCE));
        HitResult hit = player.level().clip(new ClipContext(focus, wanted, ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE, player));
        double reach = hit.getType() == HitResult.Type.MISS ? 1.0
                : Math.max(0.2, hit.getLocation().distanceTo(focus) / wanted.distanceTo(focus) - 0.08);
        Vec3 position = focus.lerp(wanted, reach);
        Vec3 view = focus.subtract(position);
        camera.setPosition(position.x, position.y, position.z);
        event.setYaw(lockedYaw + 180.0F);
        event.setPitch((float) -Math.toDegrees(Math.atan2(view.y, view.horizontalDistance())));
        event.setRoll(0.0F);
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (isCameraActive()) {
            event.setCanceled(true);
        }
    }

    public static boolean isCameraActive() {
        PlayerLife life = ClientConfig.TOILET_CAMERA.get() ? running() : null;
        return life != null && life.isAdult();
    }

    // ---- pose offset -----------------------------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        if (event.getEntity() == Minecraft.getInstance().player && Minecraft.getInstance().screen == null
                && isCameraActive() && ClientConfig.FIRST_PERSON.get()) {
            // The game sets this again before the next time it draws a player.
            event.getRenderer().getModel().head.visible = false;
            event.getRenderer().getModel().hat.visible = false;
        }
        event.getPoseStack().pushPose();
        event.getPoseStack().translate(0.0F, -ToiletAnimation.drop(event.getEntity(), event.getPartialTick()), 0.0F);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderedPlayer(RenderPlayerEvent.Post event) {
        event.getPoseStack().popPose();
    }
}
