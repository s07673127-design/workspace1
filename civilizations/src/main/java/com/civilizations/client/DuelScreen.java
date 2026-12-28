package com.civilizations.client;

import com.civilizations.dialogue.DialogueView;
import com.civilizations.network.CivNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;

/** The challenge before a duel and the decision about the defeated warrior after it. Always exactly two answers. */
final class DuelScreen extends TalkScreen {
    private static final int WIDTH = 292;
    private static final int HEIGHT = 196;

    private final DialogueView view;
    private final boolean decision;
    private int left;
    private int top;

    DuelScreen(DialogueView view) {
        super(Component.translatable(view.kind() == DialogueView.Kind.DUEL_DECISION ? "screen.civilizations.decision"
                : "screen.civilizations.duel"), view.entity(), view.civilization());
        this.view = view;
        this.decision = view.kind() == DialogueView.Kind.DUEL_DECISION;
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        int buttonWidth = (WIDTH - 32) / 2;
        for (int i = 0; i < view.options().size(); i++) {
            DialogueView.Option option = view.options().get(i);
            addRenderableWidget(new CivButton(texture, left + 14 + i * (buttonWidth + 4), top + HEIGHT - 52, buttonWidth, 24,
                    option.label(), i == 0 ? CivGui.GOOD : CivGui.BAD, () -> {
                // The answer of the server, if there is one, opens the next window.
                minecraft.setScreen(null);
                CivNetwork.choose(entityId, option.action());
            }));
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        CivGui.panel(graphics, texture, left, top, WIDTH, HEIGHT);
        graphics.drawCenteredString(font, title, left + WIDTH / 2, top + 13, CivGui.accent(civilization));
        CivGui.divider(graphics, texture, left + 40, top + 25, WIDTH - 80);
        CivGui.portrait(graphics, texture, citizen(), left + 14, top + 35, 78, 104, mouseX, mouseY);
        int x = left + 102;
        int y = top + 37;
        graphics.drawString(font, view.name(), x, y, CivGui.accent(civilization), true);
        CivGui.fitted(graphics, font, view.title(), x, y + 11, WIDTH - 116, CivGui.MUTED);
        y += 25;
        if (citizen() instanceof LivingEntity warrior && !decision) {
            graphics.blit(texture, x, y, 104, 160, 16, 16);
            graphics.drawString(font, Component.translatable("screen.civilizations.duel.health",
                    Math.round(warrior.getMaxHealth() / 2.0F)), x + 20, y + 4, CivGui.TEXT, false);
            y += 20;
        }
        for (Component line : view.lines()) {
            y = CivGui.wrapped(graphics, font, line, x, y, WIDTH - 116, CivGui.TEXT);
        }
        int buttonWidth = (WIDTH - 32) / 2;
        for (int i = 0; i < view.options().size(); i++) {
            CivGui.wrapped(graphics, font, Component.translatable("screen.civilizations." + view.options().get(i).action()),
                    left + 16 + i * (buttonWidth + 4), top + HEIGHT - 26, buttonWidth - 4, CivGui.MUTED);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }
}
