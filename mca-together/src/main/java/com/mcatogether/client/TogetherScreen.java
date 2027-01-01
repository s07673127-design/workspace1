package com.mcatogether.client;

import com.mcatogether.Act;
import com.mcatogether.Net;
import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;

/** Everything that can be done together, for partners on the left, for everybody on the right. */
public final class TogetherScreen extends Screen {
    private final VillagerEntityMCA npc;
    /** The window of MCA; the server closes every window as soon as that one says goodbye, so it does so last. */
    private final Screen before;
    private boolean choosing;

    public TogetherScreen(VillagerEntityMCA npc, Screen before) {
        super(Component.translatable("gui.mcatogether.title", npc.getDisplayName()));
        this.npc = npc;
        this.before = before;
    }

    @Override
    protected void init() {
        if (choosing) {
            for (int i = 0; i < 3; i++) {
                int choice = i;
                addRenderableWidget(Button.builder(Component.translatable("chat.mcatogether.rps." + i), button -> ask(Act.ROCK_PAPER_SCISSORS, choice))
                        .bounds(width / 2 - 155 + i * 105, height / 2 - 10, 100, 20).build());
            }
            return;
        }
        int wide = Math.min(140, (width - 30) / 3);
        int top = Math.max(34, height / 2 - 90);
        int friends = 0;
        int partners = 0;
        for (Act act : Act.values()) {
            if (act.who == Act.Who.ALONE) {
                continue;
            }
            boolean partner = act.who == Act.Who.PARTNER;
            int place = partner ? partners++ : friends++;
            int column = partner ? 0 : 1 + place / 7;
            int x = width / 2 - wide * 3 / 2 - 5 + column * (wide + 5);
            addRenderableWidget(Button.builder(ClientEvents.name(act), button -> {
                if (act == Act.ROCK_PAPER_SCISSORS) {
                    choosing = true;
                    rebuildWidgets();
                } else {
                    ask(act, 0);
                }
            }).bounds(x, top + 14 + place % 7 * 23, wide, 20).tooltip(Tooltip.create(Component.translatable("gui.mcatogether." + act.id() + ".tip")
                    .append(act.hearts > 0 ? Component.translatable("gui.mcatogether.needs", act.hearts) : Component.empty()))).build());
        }
    }

    @Override
    public void onClose() {
        before.onClose();
    }

    private void ask(Act act, int choice) {
        Net.toServer(new Net.Ask(npc.getId(), act, choice));
        onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.drawCenteredString(font, title, width / 2, 12, 0xFFFFFF);
        if (choosing) {
            graphics.drawCenteredString(font, Component.translatable("gui.mcatogether.choose"), width / 2, height / 2 - 30, 0xFFE0E6);
        } else {
            int wide = Math.min(140, (width - 30) / 3);
            int top = Math.max(34, height / 2 - 90);
            int x = width / 2 - wide * 3 / 2 - 5;
            graphics.drawString(font, Component.translatable("gui.mcatogether.partner"), x + 2, top, 0xFFB0C0);
            graphics.drawString(font, Component.translatable("gui.mcatogether.friends"), x + wide + 7, top, 0xFFE9A0);
            graphics.drawCenteredString(font, Component.translatable("gui.mcatogether.end"), width / 2, height - 16, 0xB0B0B0);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void tick() {
        LivingEntity player = minecraft == null ? null : minecraft.player;
        if (player == null || !npc.isAlive() || npc.distanceTo(player) > 10) {
            onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
