package com.realisticlife.client;

import com.realisticlife.RealisticLife;
import com.realisticlife.config.ClientConfig;
import com.realisticlife.life.PlayerLife;
import com.realisticlife.toilet.ToiletNeed;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** Two rows of ten icons in the style of the thirst bar, stacked above whatever is already on the right side. */
public final class NeedsOverlay {
    private static final ResourceLocation ICONS = RealisticLife.id("textures/gui/icons.png");
    private static final RandomSource RANDOM = RandomSource.create();

    private NeedsOverlay() {
    }

    public static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ClientConfig.SHOW_HUD.get() || minecraft.player == null || minecraft.options.hideGui
                || !gui.shouldDrawSurvivalElements()) {
            return;
        }
        PlayerLife life = PlayerLife.get(minecraft.player);
        if (life == null) {
            return;
        }
        gui.setupOverlayRenderState(true, false);
        row(gui, graphics, life, ToiletNeed.URINATION, width, height, ClientConfig.URINATION_X.get(),
                ClientConfig.URINATION_Y.get());
        row(gui, graphics, life, ToiletNeed.DEFECATION, width, height, ClientConfig.DEFECATION_X.get(),
                ClientConfig.DEFECATION_Y.get());
    }

    private static void row(ForgeGui gui, GuiGraphics graphics, PlayerLife life, ToiletNeed need, int width, int height,
                            int offsetX, int offsetY) {
        float level = life.level(need);
        int halves = Mth.ceil(level * 20.0F);
        int right = width / 2 + 91 + offsetX;
        int top = height - gui.rightHeight + offsetY;
        gui.rightHeight += 10;
        RANDOM.setSeed(gui.getGuiTicks() * 312871L + need.ordinal());
        for (int i = 0; i < 10; i++) {
            int x = right - i * 8 - 9;
            // Trembles like an empty food or thirst bar, here when the need is urgent.
            int y = top + (level >= 0.9F ? RANDOM.nextInt(3) - 1 : 0);
            int v = need.ordinal() * 9;
            graphics.blit(ICONS, x, y, 0, v, 9, 9, 32, 32);
            if (halves > i * 2) {
                graphics.blit(ICONS, x, y, halves == i * 2 + 1 ? 18 : 9, v, 9, 9, 32, 32);
            }
        }
    }
}
