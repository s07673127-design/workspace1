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
    private static float lockedYaw;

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
        while (ClientSetup.CLOTHING_KEY.consumeClick()) {
            if (minecraft.screen == null) {
                LifeNetwork.sendToServer(new LifeNetwork.OpenClothing());
            }
        }
        if (life != null && !wasActive) {
            lockedYaw = minecraft.player.getYRot();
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

    /** Male characters turn with the left and right keys while urinating, nobody walks. Jump and sneak cancel. */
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
            lockedYaw += (input.right ? TURN_SPEED : 0.0F) - (input.left ? TURN_SPEED : 0.0F);
        }
        input.forwardImpulse = 0.0F;
        input.leftImpulse = 0.0F;
        input.up = input.down = input.left = input.right = false;
        input.jumping = false;
        input.shiftKeyDown = false;
        event.getEntity().setSprinting(false);
    }

    /** The mouse does not turn the character meanwhile, so the camera in front of it stays calm. */
    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (event.phase == TickEvent.Phase.START && wasActive && player != null && running() != null) {
            player.setYRot(lockedYaw);
            player.yBodyRot = Mth.rotLerp(0.3F, player.yBodyRot, lockedYaw);
            player.yHeadRot = lockedYaw;
            player.setXRot(0.0F);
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
        double height = 1.8 * ToiletAnimation.scale(player);
        // Low and tilted slightly upwards, with the whole figure in view.
        Vec3 focus = feet.add(0.0, height * 0.46, 0.0);
        Vec3 wanted = feet.add(0.0, height * 0.34, 0.0)
                .add(Vec3.directionFromRotation(0.0F, player.getYRot()).scale(CAMERA_DISTANCE));
        HitResult hit = player.level().clip(new ClipContext(focus, wanted, ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE, player));
        double reach = hit.getType() == HitResult.Type.MISS ? 1.0
                : Math.max(0.2, hit.getLocation().distanceTo(focus) / wanted.distanceTo(focus) - 0.08);
        Vec3 position = focus.lerp(wanted, reach);
        Vec3 view = focus.subtract(position);
        camera.detached = true;
        camera.setPosition(position.x, position.y, position.z);
        event.setYaw(player.getYRot() + 180.0F);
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
        event.getPoseStack().pushPose();
        event.getPoseStack().translate(0.0F, -ToiletAnimation.drop(event.getEntity(), event.getPartialTick()), 0.0F);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderedPlayer(RenderPlayerEvent.Post event) {
        event.getPoseStack().popPose();
    }
}
