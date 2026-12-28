package com.civilizations.client;

import com.civilizations.BuiltinContent;
import com.civilizations.Civilizations;
import com.civilizations.api.Civilization;
import com.civilizations.api.CivilizationsApi;
import com.civilizations.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.EnderMan;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Shared look of all windows: every civilization has its own texture with the same layout. */
final class CivGui {
    static final int TEXT = 0xFFF0E6D8;
    static final int MUTED = 0xFFA99CB0;
    static final int GOOD = 0xFF8FE07A;
    static final int BAD = 0xFFFF7A66;

    private CivGui() {
    }

    static Civilization civilization(ResourceLocation id) {
        Civilization civilization = CivilizationsApi.civilization(id);
        return civilization == null ? BuiltinContent.PIGLIN : civilization;
    }

    static ResourceLocation texture(Civilization civilization) {
        ResourceLocation own = civilization.id().withPath(path -> "textures/gui/" + path + ".png");
        return Minecraft.getInstance().getResourceManager().getResource(own).isPresent() ? own
                : Civilizations.id("textures/gui/piglin.png");
    }

    static int accent(Civilization civilization) {
        return 0xFF000000 | civilization.color();
    }

    static void panel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height) {
        graphics.blitNineSliced(texture, x, y, width, height, 12, 64, 64, 0, 0);
    }

    static void inset(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height) {
        graphics.blitNineSliced(texture, x, y, width, height, 4, 64, 64, 64, 0);
    }

    /** @param state 0 normal, 1 hovered or selected, 2 disabled */
    static void button(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height, int state) {
        graphics.blitNineSliced(texture, x, y, width, height, 4, 64, 20, 0, 64 + state * 20);
    }

    static void slot(GuiGraphics graphics, ResourceLocation texture, int x, int y) {
        graphics.blit(texture, x, y, 128, 0, 18, 18);
    }

    static void divider(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width) {
        int cap = Math.min(70, width / 2 - 6);
        for (int middle = x + cap; middle < x + width - cap; middle += 10) {
            graphics.blit(texture, middle, y, 60, 144, Math.min(10, x + width - cap - middle), 5);
        }
        graphics.blit(texture, x, y, 0, 144, cap, 5);
        graphics.blit(texture, x + width - cap, y, 160 - cap, 144, cap, 5);
        graphics.blit(texture, x + width / 2 - 3, y, 77, 144, 6, 5);
    }

    static void emblem(GuiGraphics graphics, ResourceLocation texture, int x, int y) {
        graphics.blit(texture, x, y, 0, 160, 32, 32);
    }

    /** Reputation from 0 to 100 with a mark at the start of every level. */
    static void reputationBar(GuiGraphics graphics, Civilization civilization, ResourceLocation texture, int x, int y, int width,
                              float reputation) {
        graphics.blitNineSliced(texture, x, y, width, 8, 2, 160, 8, 0, 128);
        int filled = Math.round((width - 2) * reputation / Civilization.MAX_REPUTATION);
        if (filled > 0) {
            graphics.blit(texture, x + 1, y + 1, 1, 137, filled, 6);
        }
        for (int start : civilization.levelStarts()) {
            if (start > 0) {
                int mark = x + 1 + (width - 2) * start / Civilization.MAX_REPUTATION;
                graphics.fill(mark, y + 1, mark + 1, y + 7, 0x90000000);
            }
        }
    }

    /** Head and shoulders of a citizen, looking at the mouse. */
    static void portrait(GuiGraphics graphics, ResourceLocation texture, @Nullable Entity entity, int x, int y, int width,
                         int height, float mouseX, float mouseY) {
        inset(graphics, texture, x, y, width, height);
        if (entity instanceof LivingEntity living && ClientConfig.PORTRAITS.get()) {
            boolean tall = living instanceof EnderMan;
            int scale = Math.round(height * 1.05F / (living.getBbHeight() * (tall ? 0.42F : 0.8F)));
            int top = y + Math.round(height * 0.12F);
            int feet = top + Math.round(living.getBbHeight() * scale);
            int eyes = top + Math.round((living.getBbHeight() - living.getEyeHeight()) * scale);
            graphics.enableScissor(x + 2, y + 2, x + width - 2, y + height - 2);
            Component name = living.getCustomName();
            living.setCustomName(null);
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, x + width / 2, feet, scale, x + width / 2.0F - mouseX,
                    eyes - mouseY, living);
            living.setCustomName(name);
            graphics.disableScissor();
        }
    }

    static int wrapped(GuiGraphics graphics, Font font, Component text, int x, int y, int width, int color) {
        for (FormattedCharSequence line : font.split(text, width)) {
            graphics.drawString(font, line, x, y, color, false);
            y += 10;
        }
        return y;
    }

    /** One line, shortened with dots if it does not fit. */
    static void fitted(GuiGraphics graphics, Font font, Component text, int x, int y, int width, int color) {
        if (font.width(text) <= width) {
            graphics.drawString(font, text, x, y, color, false);
        } else {
            graphics.drawString(font, font.plainSubstrByWidth(text.getString(), width - font.width("...")) + "...", x, y, color, false);
        }
    }

    static int height(Font font, List<Component> lines, int width) {
        return lines.stream().mapToInt(line -> font.split(line, width).size() * 10).sum();
    }
}
