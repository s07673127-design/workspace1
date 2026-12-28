package com.realisticlife.client;

import com.realisticlife.RealisticLife;
import com.realisticlife.clothing.ClothingMenu;
import com.realisticlife.life.PlayerLife;
import com.realisticlife.toilet.ToiletNeed;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public class ClothingScreen extends AbstractContainerScreen<ClothingMenu> {
    private static final ResourceLocation BACKGROUND = RealisticLife.id("textures/gui/clothing.png");

    public ClothingScreen(ClothingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        for (Slot slot : menu.slots) {
            if (slot instanceof ClothingMenu.ClothingSlot clothing && slot.isActive()) {
                int x = leftPos + slot.x - 1;
                int y = topPos + slot.y - 1;
                graphics.blit(BACKGROUND, x, y, 176, 0, 18, 18);
                if (!slot.hasItem()) {
                    graphics.blit(BACKGROUND, x + 1, y + 1, 176, 18 + clothing.type().ordinal() * 16, 16, 16);
                }
            }
        }
        if (minecraft != null && minecraft.player != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, leftPos + 51, topPos + 75, 30,
                    leftPos + 51 - mouseX, topPos + 25 - mouseY, minecraft.player);
            PlayerLife life = PlayerLife.get(minecraft.player);
            if (life != null) {
                bar(graphics, life, ToiletNeed.URINATION, topPos + 31, 0xFFE3C63A);
                bar(graphics, life, ToiletNeed.DEFECATION, topPos + 57, 0xFF8A5A2E);
            }
        }
    }

    private void bar(GuiGraphics graphics, PlayerLife life, ToiletNeed need, int y, int color) {
        int x = leftPos + 106;
        graphics.fill(x, y, x + 62, y + 6, 0xFF373737);
        graphics.fill(x + 1, y + 1, x + 1 + Math.round(60 * life.level(need)), y + 5, color);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 104, 8, 0x404040, false);
        graphics.drawString(font, Component.translatable("need.realisticlife.urination"), 106, 21, 0x404040, false);
        graphics.drawString(font, Component.translatable("need.realisticlife.defecation"), 106, 47, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
