package com.civilizations.client;

import com.civilizations.api.Civilization;
import com.civilizations.trade.TradeMenu;
import com.civilizations.trade.TradeOffer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Trading with Piglins and, opened by eye contact, with Endermen. One click trades once, Shift trades everything. */
final class TradeScreen extends AbstractContainerScreen<TradeMenu> {
    private static final int LIST_X = 10;
    private static final int LIST_Y = 24;
    private static final int ROW_WIDTH = 70;
    private static final int ROW_HEIGHT = 20;
    private static final int ROWS = 9;

    private final Civilization civilization;
    private final ResourceLocation texture;
    private int scroll;

    TradeScreen(TradeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        civilization = menu.civilization();
        texture = CivGui.texture(civilization);
        imageWidth = TradeMenu.INVENTORY_X + 9 * 18 + 12;
        imageHeight = TradeMenu.INVENTORY_Y + 58 + 18 + 10;
    }

    private int maxScroll() {
        return Math.max(0, menu.offers().size() - ROWS);
    }

    /** Index of the offer below the mouse or -1. */
    private int offerAt(double mouseX, double mouseY) {
        double x = mouseX - leftPos - LIST_X;
        double y = mouseY - topPos - LIST_Y;
        int row = Mth.floor(y / ROW_HEIGHT);
        return x >= 0 && x < ROW_WIDTH && y >= 0 && row < ROWS && row + scroll < menu.offers().size() ? row + scroll : -1;
    }

    private boolean isLocked(TradeOffer offer) {
        return menu.reputation() < offer.reputation();
    }

    private boolean isPossible(int index) {
        TradeOffer offer = menu.offers().get(index);
        return !isLocked(offer) && menu.left(index) > 0 && menu.canAfford(offer);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        int hovered = offerAt(mouseX, mouseY);
        if (hovered >= 0) {
            TradeOffer offer = menu.offers().get(hovered);
            int x = mouseX - leftPos - LIST_X;
            ItemStack stack = x < 19 ? offer.cost() : x < 37 ? offer.secondCost() : x >= 50 ? offer.result() : ItemStack.EMPTY;
            if (!stack.isEmpty()) {
                graphics.renderTooltip(font, stack, mouseX, mouseY);
            }
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        CivGui.panel(graphics, texture, leftPos, topPos, imageWidth, imageHeight);
        CivGui.inset(graphics, texture, leftPos + LIST_X - 2, topPos + LIST_Y - 2, ROW_WIDTH + 4, ROWS * ROW_HEIGHT + 4);
        menu.slots.forEach(slot -> CivGui.slot(graphics, texture, leftPos + slot.x - 1, topPos + slot.y - 1));
        int hovered = offerAt(mouseX, mouseY);
        for (int row = 0; row < ROWS && row + scroll < menu.offers().size(); row++) {
            renderOffer(graphics, row + scroll, leftPos + LIST_X, topPos + LIST_Y + row * ROW_HEIGHT, hovered == row + scroll);
        }
        if (maxScroll() > 0) {
            int track = ROWS * ROW_HEIGHT;
            int bar = track * ROWS / menu.offers().size();
            int y = topPos + LIST_Y + (track - bar) * scroll / maxScroll();
            graphics.fill(leftPos + LIST_X + ROW_WIDTH, y, leftPos + LIST_X + ROW_WIDTH + 2, y + bar, CivGui.accent(civilization));
        }
        CivGui.portrait(graphics, texture, menu.trader(), leftPos + TradeMenu.INVENTORY_X - 1, topPos + 24, 56, 92, mouseX, mouseY);
        renderDetails(graphics, hovered);
    }

    private void renderOffer(GuiGraphics graphics, int index, int x, int y, boolean hovered) {
        TradeOffer offer = menu.offers().get(index);
        boolean possible = isPossible(index);
        CivGui.button(graphics, texture, x, y, ROW_WIDTH, ROW_HEIGHT, !possible ? 2 : hovered ? 1 : 0);
        item(graphics, offer.cost(), x + 2, y + 2);
        item(graphics, offer.secondCost(), x + 20, y + 2);
        item(graphics, offer.result(), x + 52, y + 2);
        if (isLocked(offer)) {
            graphics.pose().pushPose();
            graphics.pose().translate(0.0F, 0.0F, 300.0F);
            graphics.fill(x + 1, y + 1, x + ROW_WIDTH - 1, y + ROW_HEIGHT - 1, 0xA0100C10);
            graphics.blit(texture, x + ROW_WIDTH / 2 - 8, y + 2, 32, 160, 16, 16);
            graphics.pose().popPose();
        } else {
            graphics.blit(texture, x + 38, y + 5, menu.left(index) > 0 ? 48 : 60, 160, 12, 10);
        }
    }

    private void item(GuiGraphics graphics, ItemStack stack, int x, int y) {
        if (!stack.isEmpty()) {
            graphics.renderItem(stack, x, y);
            graphics.renderItemDecorations(font, stack, x, y);
        }
    }

    private void renderDetails(GuiGraphics graphics, int hovered) {
        int x = leftPos + TradeMenu.INVENTORY_X + 60;
        int y = topPos + 26;
        int width = imageWidth - TradeMenu.INVENTORY_X - 60 - 12;
        int level = civilization.level(menu.reputation());
        CivGui.fitted(graphics, font, civilization.levelName(level), x, y, width, CivGui.accent(civilization));
        CivGui.reputationBar(graphics, civilization, texture, x, y + 11, width, menu.reputation());
        y += 24;
        if (hovered < 0) {
            CivGui.wrapped(graphics, font, Component.translatable(menu.isEyeContact() ? "screen.civilizations.trade.eye"
                    : "screen.civilizations.trade.hint"), x, y, width, CivGui.MUTED);
            return;
        }
        TradeOffer offer = menu.offers().get(hovered);
        y = CivGui.wrapped(graphics, font, offer.result().getHoverName(), x, y, width, CivGui.TEXT) + 2;
        if (isLocked(offer)) {
            CivGui.wrapped(graphics, font, Component.translatable("screen.civilizations.trade.locked", offer.reputation(),
                    civilization.levelName(civilization.level(offer.reputation()))), x, y, width, CivGui.BAD);
        } else {
            CivGui.wrapped(graphics, font, menu.left(hovered) > 0
                            ? Component.translatable("screen.civilizations.trade.left", menu.left(hovered))
                            : Component.translatable("screen.civilizations.trade.sold_out"), x, y, width,
                    menu.left(hovered) > 0 ? CivGui.GOOD : CivGui.BAD);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, LIST_X, 11, CivGui.accent(civilization), true);
        if (menu.isEyeContact()) {
            graphics.blit(texture, imageWidth / 2 - 16, 6, 72, 160, 32, 16);
        }
        CivGui.fitted(graphics, font, playerInventoryTitle, TradeMenu.INVENTORY_X, TradeMenu.INVENTORY_Y - 11, 160, CivGui.MUTED);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int index = offerAt(mouseX, mouseY);
        if (index >= 0 && button == 0) {
            if (isPossible(index)) {
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, index + (hasShiftDown() ? TradeMenu.TRADE_ALL : 0));
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        scroll = Mth.clamp(scroll - (int) Math.signum(delta), 0, maxScroll());
        return true;
    }
}
