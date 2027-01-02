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

/** Everything that can be done together, on three pages. */
public final class TogetherScreen extends Screen {
    private final VillagerEntityMCA npc;
    /** The window of MCA; the server closes every window as soon as that one says goodbye, so it does so last. */
    private final Screen before;
    private Act choosing;
    /** Stays for the next time. */
    private static int tab;

    public TogetherScreen(VillagerEntityMCA npc, Screen before) {
        super(Component.translatable("gui.mcatogether.title", npc.getDisplayName()));
        this.npc = npc;
        this.before = before;
    }

    @Override
    protected void init() {
        if (choosing != null) {
            for (int i = 0; i < 3; i++) {
                int choice = i;
                addRenderableWidget(Button.builder(Component.translatable((choosing == Act.RATE_OUTFIT ? "gui.mcatogether.rate." : "chat.mcatogether.rps.") + i), button -> ask(choosing, choice))
                        .bounds(width / 2 - 155 + i * 105, height / 2 - 10, 100, 20).build());
            }
            return;
        }
        int wide = wide();
        int top = top();
        int narrow = (wide * 3 - 5) / 4;
        for (int i = 0; i < 4; i++) {
            int next = i;
            Button button = Button.builder(Component.translatable("gui.mcatogether.tab." + i), pressed -> {
                tab = next;
                rebuildWidgets();
            }).bounds(left() + i * (narrow + 5), top - 26, narrow, 20).build();
            button.active = i != tab;
            addRenderableWidget(button);
        }
        int place = 0;
        for (Act act : Act.values()) {
            if (tab(act) != tab) {
                continue;
            }
            addRenderableWidget(Button.builder(ClientEvents.name(act), button -> {
                if (act == Act.ROCK_PAPER_SCISSORS || act == Act.RATE_OUTFIT) {
                    choosing = act;
                    rebuildWidgets();
                } else {
                    ask(act, 0);
                }
            }).bounds(left() + place / 7 * (wide + 5), top + place % 7 * 23, wide, 20).tooltip(Tooltip.create(Component.translatable("gui.mcatogether." + act.id() + ".tip")
                    .append(act.hearts > 0 ? Component.translatable("gui.mcatogether.needs", act.hearts) : Component.empty()))).build());
            place++;
        }
    }

    /** Partner, in bed and bath, friends, village; -1 for what nobody can ask for. */
    private static int tab(Act act) {
        if (act.invites()) {
            return 3;
        }
        return switch (act.who) {
            case PARTNER -> act.inBed() || act.bath() ? 1 : 0;
            case FRIEND, BEST -> 2;
            case VILLAGE -> 3;
            case ALONE -> act.toilet() ? 3 : -1;
        };
    }

    private int wide() {
        return Math.min(140, (width - 30) / 3);
    }

    private int left() {
        return width / 2 - wide() * 3 / 2 - 5;
    }

    private int top() {
        return Math.max(52, height / 2 - 70);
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
        if (choosing != null) {
            graphics.drawCenteredString(font, Component.translatable(choosing == Act.RATE_OUTFIT ? "gui.mcatogether.choose.rate" : "gui.mcatogether.choose"), width / 2, height / 2 - 30, 0xFFE0E6);
        } else {
            if (tab == 3) {
                int x = left() + wide() + 15;
                graphics.drawString(font, Component.translatable("gui.mcatogether.toilet"), x, top() + 4, 0xFFE9A0);
                NeedSigns.bars(graphics, npc, x, top() + 18, wide());
            }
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
