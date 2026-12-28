package com.civilizations.client;

import com.civilizations.config.ClientConfig;
import com.civilizations.dialogue.DialogueView;
import com.civilizations.network.CivNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/** Conversation with a Piglin, an Enderman or an Elder. */
final class DialogueScreen extends TalkScreen {
    private static final int WIDTH = 312;
    private static final int TEXT_X = 84;
    private static final int TEXT_WIDTH = WIDTH - TEXT_X - 14;
    private static final int HEADER = 108;

    private final DialogueView view;
    private int left;
    private int top;
    private int panelHeight;
    private int age;

    DialogueScreen(DialogueView view) {
        super(view.name(), view.entity(), view.civilization());
        this.view = view;
    }

    @Override
    protected void init() {
        List<DialogueView.Option> options = view.options();
        int rows = (options.size() + 2) / 2;
        panelHeight = HEADER + rows * 21 + 12;
        left = (width - WIDTH) / 2;
        top = Math.max(4, height - panelHeight - 14);
        int half = (WIDTH - 28) / 2;
        for (int i = 0; i <= options.size(); i++) {
            int x = left + 12 + i % 2 * (half + 4);
            int y = top + HEADER + i / 2 * 21;
            if (i == options.size()) {
                addRenderableWidget(new CivButton(texture, x, y, i % 2 == 0 ? half * 2 + 4 : half, 19,
                        Component.translatable("option.civilizations.bye"), CivGui.MUTED, this::onClose));
            } else {
                DialogueView.Option option = options.get(i);
                addRenderableWidget(new CivButton(texture, x, y, half, 19, option.label(), CivGui.TEXT,
                        () -> CivNetwork.choose(entityId, option.action())).enabled(option.enabled()).hint(option.hint()));
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        age++;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        CivGui.panel(graphics, texture, left, top, WIDTH, panelHeight);
        CivGui.portrait(graphics, texture, citizen(), left + 12, top + 12, 64, 88, mouseX, mouseY);
        graphics.drawString(font, view.name(), left + TEXT_X, top + 13, CivGui.accent(civilization), true);
        CivGui.fitted(graphics, font, view.title(), left + TEXT_X, top + 24, TEXT_WIDTH, CivGui.MUTED);
        CivGui.reputationBar(graphics, civilization, texture, left + TEXT_X, top + 36, 100, view.reputation());
        CivGui.fitted(graphics, font, Component.literal(view.reputation() + "  ").append(civilization.levelName(
                civilization.level(view.reputation()))), left + TEXT_X + 106, top + 36, TEXT_WIDTH - 106, CivGui.TEXT);
        CivGui.divider(graphics, texture, left + TEXT_X, top + 46, TEXT_WIDTH);
        renderText(graphics, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /** The text appears as if it was spoken. */
    private void renderText(GuiGraphics graphics, float partialTick) {
        int speed = ClientConfig.TEXT_SPEED.get();
        int visible = speed == 0 ? Integer.MAX_VALUE : (int) ((age + partialTick) * speed);
        int y = top + 54;
        List<FormattedCharSequence> lines = new ArrayList<>();
        view.lines().forEach(line -> lines.addAll(font.split(line, TEXT_WIDTH)));
        for (FormattedCharSequence line : lines) {
            if (visible <= 0 || y > top + HEADER - 9) {
                break;
            }
            int budget = visible;
            int[] shown = {0};
            graphics.drawString(font, sink -> line.accept((index, style, codePoint) ->
                    shown[0]++ < budget && sink.accept(index, style, codePoint)), left + TEXT_X, y, CivGui.TEXT, false);
            visible -= shown[0];
            y += 10;
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        age += 10_000;
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
