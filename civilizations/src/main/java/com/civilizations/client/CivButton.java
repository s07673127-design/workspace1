package com.civilizations.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** A button in the style of a civilization. */
final class CivButton extends AbstractButton {
    private final ResourceLocation texture;
    private final int color;
    private final Runnable action;
    boolean selected;

    CivButton(ResourceLocation texture, int x, int y, int width, int height, Component label, int color, Runnable action) {
        super(x, y, width, height, label);
        this.texture = texture;
        this.color = color;
        this.action = action;
        if (Minecraft.getInstance().font.width(label) > width - 10) {
            setTooltip(Tooltip.create(label));
        }
    }

    CivButton hint(Component hint) {
        if (!hint.getString().isEmpty()) {
            setTooltip(Tooltip.create(hint));
        }
        return this;
    }

    CivButton enabled(boolean enabled) {
        active = enabled;
        return this;
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        CivGui.button(graphics, texture, getX(), getY(), getWidth(), getHeight(), !active ? 2 : isHoveredOrFocused() || selected ? 1 : 0);
        Font font = Minecraft.getInstance().font;
        int textWidth = Math.min(font.width(getMessage()), getWidth() - 10);
        CivGui.fitted(graphics, font, getMessage(), getX() + (getWidth() - textWidth) / 2, getY() + (getHeight() - 8) / 2,
                getWidth() - 10, active ? color : 0xFF7C7480);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
