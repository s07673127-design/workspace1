package com.realisticlife.client;

import com.realisticlife.life.PlayerLife;
import com.realisticlife.network.LifeNetwork;
import com.realisticlife.toilet.ToiletNeed;
import com.realisticlife.toilet.ToiletPose;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Choice of need and pose; one click starts the interaction. */
public class ToiletScreen extends Screen {
    private static final int BUTTON_WIDTH = 90;
    private static final int GAP = 6;
    private static final int ROW = 52;

    public ToiletScreen() {
        super(Component.translatable("screen.realisticlife.toilet"));
    }

    private int left() {
        return (width - 3 * BUTTON_WIDTH - 2 * GAP) / 2;
    }

    private int top() {
        return height / 2 - 40;
    }

    @Override
    protected void init() {
        for (ToiletNeed need : ToiletNeed.values()) {
            for (ToiletPose pose : ToiletPose.values()) {
                addRenderableWidget(Button.builder(Component.translatable("pose.realisticlife." + pose.id()), button -> {
                    LifeNetwork.sendToServer(new LifeNetwork.StartToilet(need, pose));
                    onClose();
                }).bounds(left() + pose.ordinal() * (BUTTON_WIDTH + GAP), top() + 14 + need.ordinal() * ROW,
                        BUTTON_WIDTH, 20).build());
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.drawCenteredString(font, title, width / 2, top() - 22, 0xFFFFFF);
        PlayerLife life = minecraft == null || minecraft.player == null ? null : PlayerLife.get(minecraft.player);
        for (ToiletNeed need : ToiletNeed.values()) {
            int percent = life == null ? 0 : Math.round(life.level(need) * 100.0F);
            graphics.drawString(font, Component.translatable("screen.realisticlife." + need.id(), percent), left(),
                    top() + need.ordinal() * ROW, 0xE8D8B0);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
