package com.civilizations.client;

import com.civilizations.BuiltinContent;
import com.civilizations.api.Civilization;
import com.civilizations.citizen.Memory;
import com.civilizations.network.CivNetwork;
import com.civilizations.network.Profile;
import com.civilizations.quest.QuestView;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.List;
import java.util.Map;

/** The standing with every civilization, what they remember and the running quests. */
final class ReputationScreen extends Screen {
    private static final int WIDTH = 320;
    private static final int HEIGHT = 224;
    private static final int CARD_WIDTH = 144;
    private static final int PER_PAGE = 2;

    private final ResourceLocation texture = CivGui.texture(BuiltinContent.PIGLIN);
    private int page;
    private int left;
    private int top;

    ReputationScreen() {
        super(Component.translatable("screen.civilizations.reputation"));
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = Math.max(2, (height - HEIGHT) / 2);
        int pages = Math.max(1, Mth.positiveCeilDiv(ClientPackets.currentProfile().standings().size(), PER_PAGE));
        if (pages > 1) {
            addRenderableWidget(new CivButton(texture, left + WIDTH - 34, top + 7, 20, 14, Component.literal(">"), CivGui.TEXT,
                    () -> page = (page + 1) % pages));
        }
        if (minecraft.getConnection() != null) {
            CivNetwork.requestProfile();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        CivGui.panel(graphics, texture, left, top, WIDTH, HEIGHT);
        graphics.drawCenteredString(font, title, left + WIDTH / 2, top + 11, 0xFFE8B33C);
        Profile profile = ClientPackets.currentProfile();
        List<Profile.Standing> standings = profile.standings();
        for (int i = 0; i < PER_PAGE && page * PER_PAGE + i < standings.size(); i++) {
            renderCard(graphics, standings.get(page * PER_PAGE + i), left + 12 + i * (CARD_WIDTH + 8), top + 25);
        }
        renderQuests(graphics, profile.quests());
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderCard(GuiGraphics graphics, Profile.Standing standing, int x, int y) {
        Civilization civilization = CivGui.civilization(standing.civilization());
        ResourceLocation own = CivGui.texture(civilization);
        CivGui.panel(graphics, own, x, y, CARD_WIDTH, 124);
        CivGui.emblem(graphics, own, x + 9, y + 9);
        int level = civilization.level(standing.reputation());
        CivGui.fitted(graphics, font, civilization.displayName(), x + 46, y + 12, CARD_WIDTH - 54, CivGui.accent(civilization));
        graphics.drawString(font, Mth.floor(standing.reputation()) + " / 100", x + 46, y + 25, CivGui.MUTED, false);
        CivGui.fitted(graphics, font, civilization.levelName(level), x + 10, y + 43, CARD_WIDTH - 20, CivGui.TEXT);
        CivGui.reputationBar(graphics, civilization, own, x + 10, y + 54, CARD_WIDTH - 20, standing.reputation());
        int line = y + 65;
        if (standing.memories().isEmpty()) {
            CivGui.wrapped(graphics, font, Component.translatable("screen.civilizations.reputation.no_memories"), x + 10, line,
                    CARD_WIDTH - 20, CivGui.MUTED);
        }
        for (Map.Entry<Memory, Integer> memory : standing.memories().entrySet().stream()
                .sorted(Map.Entry.<Memory, Integer>comparingByValue().reversed()).limit(5).toList()) {
            CivGui.fitted(graphics, font, Component.translatable("memory.civilizations." + memory.getKey().id(), memory.getValue()),
                    x + 10, line, CARD_WIDTH - 20, memory.getKey().isGood() ? CivGui.GOOD : CivGui.BAD);
            line += 11;
        }
    }

    private void renderQuests(GuiGraphics graphics, List<QuestView> quests) {
        int y = top + 153;
        graphics.drawString(font, Component.translatable("screen.civilizations.reputation.quests"), left + 14, y, 0xFFE8B33C, false);
        CivGui.inset(graphics, texture, left + 12, y + 10, WIDTH - 24, 50);
        if (quests.isEmpty()) {
            CivGui.fitted(graphics, font, Component.translatable("screen.civilizations.reputation.no_quests"), left + 18, y + 16,
                    WIDTH - 36, CivGui.MUTED);
        }
        for (int i = 0; i < Math.min(6, quests.size()); i++) {
            QuestView quest = quests.get(i);
            // Percentage over all objectives; the exact numbers are in the window of the Elder.
            int percent = (int) (quest.goals().stream().mapToDouble(goal -> (double) goal.progress() / goal.count()).average().orElse(0.0) * 100.0);
            int x = left + 18 + i % 2 * 142;
            int lineY = y + 16 + i / 2 * 14;
            CivGui.fitted(graphics, font, quest.title(), x, lineY, 108, QuestScreen.stateColor(quest.state()));
            graphics.drawString(font, percent + "%", x + 112, lineY, CivGui.accent(CivGui.civilization(quest.civilization())), false);
        }
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (ClientSetup.OPEN_REPUTATION.matches(key, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
