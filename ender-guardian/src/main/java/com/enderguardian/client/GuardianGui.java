package com.enderguardian.client;

import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.trust.TrustLevel;
import com.enderguardian.voice.Emotion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** Shared look of the windows: night, violet light and a thin golden line. */
final class GuardianGui {
    static final int TEXT = 0xFFECE4F6;
    static final int MUTED = 0xFF9A8DB0;
    static final int VIOLET = 0xFFB566F0;
    static final int GOLD = 0xFFE2B85A;
    static final int RED = 0xFFFF7A78;
    static final int GREEN = 0xFF9BE58B;

    private GuardianGui() {
    }

    static void panel(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fillGradient(x, y, x + width, y + height, 0xE8140B22, 0xF0080410);
        frame(graphics, x, y, width, height, 0xFF3C2358);
        frame(graphics, x + 2, y + 2, width - 4, height - 4, 0x90A87C34);
        for (int corner = 0; corner < 4; corner++) {
            int cx = corner % 2 == 0 ? x : x + width - 5;
            int cy = corner < 2 ? y : y + height - 5;
            graphics.fill(cx, cy, cx + 5, cy + 5, 0xFF2A1640);
            graphics.fill(cx + 1, cy + 1, cx + 4, cy + 4, GOLD);
            graphics.fill(cx + 2, cy + 2, cx + 3, cy + 3, VIOLET);
        }
    }

    static void frame(GuiGraphics graphics, int x, int y, int width, int height, int color) {
        graphics.fill(x, y, x + width, y + 1, color);
        graphics.fill(x, y + height - 1, x + width, y + height, color);
        graphics.fill(x, y + 1, x + 1, y + height - 1, color);
        graphics.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    /** Trust from 0 to 100 with a mark at the start of every level. */
    static void trustBar(GuiGraphics graphics, int x, int y, int width, int height, int trust) {
        graphics.fill(x, y, x + width, y + height, 0xFF050208);
        frame(graphics, x, y, width, height, 0xFF4A2C6C);
        int filled = (width - 2) * trust / TrustLevel.MAX;
        graphics.fillGradient(x + 1, y + 1, x + 1 + filled, y + height - 1, 0xFFD59BFF, 0xFF7A35B8);
        for (TrustLevel level : TrustLevel.values()) {
            if (level.start() > 0) {
                int mark = x + 1 + (width - 2) * level.start() / TrustLevel.MAX;
                graphics.fill(mark, y + 1, mark + 1, y + height - 1, trust >= level.start() ? GOLD : 0xFF6A4F2A);
            }
        }
    }

    /** Her mood in one word, or nothing. */
    static Component mood(@Nullable Entity entity) {
        return entity instanceof GuardianDragon dragon && dragon.mood() != Emotion.NEUTRAL
                ? Component.translatable("mood.enderguardian." + dragon.mood().name().toLowerCase(Locale.ROOT)) : Component.empty();
    }

    static int wrapped(GuiGraphics graphics, Font font, Component text, int x, int y, int width, int color) {
        for (FormattedCharSequence line : font.split(text, width)) {
            graphics.drawString(font, line, x, y, color, false);
            y += 10;
        }
        return y;
    }

    static final class Button extends AbstractButton {
        private final int color;
        private final Runnable action;
        boolean selected;

        Button(int x, int y, int width, int height, Component label, int color, Runnable action) {
            super(x, y, width, height, label);
            this.color = color;
            this.action = action;
            if (Minecraft.getInstance().font.width(label) > width - 12) {
                setTooltip(Tooltip.create(label));
            }
        }

        @Override
        public void onPress() {
            action.run();
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean lit = isHoveredOrFocused() || selected;
            graphics.fill(getX(), getY(), getX() + width, getY() + height, lit ? 0xE0412266 : 0xB01C1030);
            graphics.fill(getX(), getY(), getX() + (lit ? 3 : 2), getY() + height, lit ? GOLD : color);
            Font font = Minecraft.getInstance().font;
            String label = getMessage().getString();
            if (font.width(label) > width - 12) {
                label = font.plainSubstrByWidth(label, width - 12 - font.width("...")) + "...";
            }
            graphics.drawString(font, label, getX() + 8, getY() + (height - 8) / 2, lit ? 0xFFFFFFFF : color, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
