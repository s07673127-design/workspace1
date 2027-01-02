package com.mcatogether.client;

import com.mcatogether.Act;
import com.mcatogether.McaTogether;
import forge.net.conczin.mca.client.gui.InteractScreen;
import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

@Mod.EventBusSubscriber(modid = McaTogether.ID, value = Dist.CLIENT)
public final class ClientEvents {
    @Nullable
    private static VillagerEntityMCA met;
    /** The real turn of a figure while it is drawn with that of the scene. */
    private static final float[] REAL = new float[6];
    @Nullable
    private static LivingEntity drawn;

    private ClientEvents() {
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            Stage.tick();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBegin(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity who = event.getEntity();
        Stage.Role role = Stage.of(who);
        drawn = null;
        if (role == null || role.act().moves()) {
            return;
        }
        float partialTick = event.getPartialTick();
        drawn = who;
        float[] now = {who.yBodyRot, who.yBodyRotO, who.yHeadRot, who.yHeadRotO, who.getXRot(), who.xRotO};
        System.arraycopy(now, 0, REAL, 0, now.length);
        if (role.blend(partialTick) > 0.5F || role.npc) {
            float yaw = Stage.yaw(role, partialTick);
            who.yBodyRot = who.yBodyRotO = who.yHeadRot = who.yHeadRotO = yaw;
        }
        if (who instanceof Player player) {
            putAway(player, role);
        }
        event.getPoseStack().pushPose();
        Stage.transform(role, who, event.getPoseStack(), partialTick);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEnd(RenderLivingEvent.Post<?, ?> event) {
        LivingEntity who = event.getEntity();
        if (who instanceof VillagerEntityMCA npc) {
            Umbrella.draw(npc, event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), event.getPartialTick());
        }
        if (who instanceof VillagerEntityMCA npc) {
            NeedSigns.draw(npc, event.getPoseStack(), event.getMultiBufferSource());
        }
        if (drawn == who) {
            drawn = null;
            event.getPoseStack().popPose();
            who.yBodyRot = REAL[0];
            who.yBodyRotO = REAL[1];
            who.yHeadRot = REAL[2];
            who.yHeadRotO = REAL[3];
            who.setXRot(REAL[4]);
            who.xRotO = REAL[5];
            if (who instanceof Player player) {
                takeBack(player);
            }
        }
    }

    // While a figure is drawn: nothing in the hands that the scene does not need, and no helmet around the own eyes.

    private static final ItemStack[] AWAY = new ItemStack[3];

    private static void putAway(Player player, Stage.Role role) {
        var inventory = player.getInventory();
        if (!role.act().needsItem()) {
            AWAY[0] = inventory.items.set(inventory.selected, ItemStack.EMPTY);
            AWAY[1] = inventory.offhand.set(0, ItemStack.EMPTY);
        }
        if (SceneCamera.isInside(player)) {
            AWAY[2] = inventory.armor.set(3, ItemStack.EMPTY);
        }
    }

    private static void takeBack(Player player) {
        var inventory = player.getInventory();
        if (AWAY[0] != null) {
            inventory.items.set(inventory.selected, AWAY[0]);
            inventory.offhand.set(0, AWAY[1]);
        }
        if (AWAY[2] != null) {
            inventory.armor.set(3, AWAY[2]);
        }
        AWAY[0] = AWAY[1] = AWAY[2] = null;
    }

    // The button in the window of MCA. MCA builds its own buttons again and again, so this one is drawn on top.

    @SubscribeEvent
    public static void onMeet(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide && event.getTarget() instanceof VillagerEntityMCA npc) {
            met = npc;
        }
    }

    private static final int WIDTH = 110;

    private static int left(net.minecraft.client.gui.screens.Screen screen) {
        return screen.width / 2 - WIDTH / 2;
    }

    private static int top(net.minecraft.client.gui.screens.Screen screen) {
        return screen.height - 72;
    }

    @SubscribeEvent
    public static void onDraw(ScreenEvent.Render.Post event) {
        if (event.getScreen() instanceof InteractScreen screen && met != null && met.isAlive()) {
            int x = left(screen);
            int y = top(screen);
            boolean over = event.getMouseX() >= x && event.getMouseX() < x + WIDTH && event.getMouseY() >= y && event.getMouseY() < y + 20;
            var graphics = event.getGuiGraphics();
            graphics.fillGradient(x, y, x + WIDTH, y + 20, over ? 0xF0A8475C : 0xE0702F40, over ? 0xF07A2F40 : 0xE04A1F2C);
            graphics.renderOutline(x, y, WIDTH, 20, over ? 0xFFFFE0E6 : 0xFFD98C9C);
            graphics.drawCenteredString(Minecraft.getInstance().font, Component.translatable("gui.mcatogether.button"), x + WIDTH / 2, y + 6, 0xFFFFFF);
        }
    }

    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getButton() == 0 && event.getScreen() instanceof InteractScreen screen && met != null && met.isAlive()
                && event.getMouseX() >= left(screen) && event.getMouseX() < left(screen) + WIDTH && event.getMouseY() >= top(screen) && event.getMouseY() < top(screen) + 20) {
            event.setCanceled(true);
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
            minecraft.setScreen(new TogetherScreen(met, screen));
        }
    }

    /** The water of the bath; its picture is grey. */
    @Mod.EventBusSubscriber(modid = McaTogether.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Colors {
        @SubscribeEvent
        public static void onRenderers(net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(com.mcatogether.Table.PLATES.get(), PlatesView::new);
        }

        @SubscribeEvent
        public static void onColors(net.minecraftforge.client.event.RegisterColorHandlersEvent.Block event) {
            event.register((state, level, pos, layer) -> 0x6FC3E6, com.mcatogether.Bath.BLOCK.get());
        }
    }

    static Component name(Act act) {
        return Component.translatable("gui.mcatogether." + act.id());
    }
}
