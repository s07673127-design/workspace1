package com.enderguardian.client;

import com.enderguardian.data.WorldMode;
import com.enderguardian.network.GuardianNetwork;
import com.enderguardian.network.Profile;
import com.enderguardian.trust.TrustLevel;
import com.enderguardian.world.MemoryStoneBlock;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The relationship at a glance: trust, quests and the memories found so far. */
final class JournalScreen extends Screen {
    private static final int WIDTH = 300;
    private static final int HEIGHT = 208;
    private static final String[] TABS = {"bond", "quests", "memories"};
    private static int tab;

    private int left;
    private int top;

    JournalScreen() {
        super(Component.translatable("key.enderguardian.journal"));
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        GuardianNetwork.requestProfile();
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            GuardianGui.Button button = new GuardianGui.Button(left + 12 + i * 93, top + 28, 90, 15,
                    Component.translatable("gui.enderguardian.tab." + TABS[i]), GuardianGui.VIOLET, () -> {
                tab = index;
                rebuildWidgets();
            });
            button.selected = tab == i;
            addRenderableWidget(button);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        Profile profile = ClientPackets.currentProfile();
        GuardianGui.panel(graphics, left, top, WIDTH, HEIGHT);
        graphics.drawString(font, profile.met() ? profile.name() : title, left + 12, top + 12, GuardianGui.GOLD, true);
        if (profile.met() && profile.mode() == WorldMode.PEACE) {
            graphics.drawString(font, TrustLevel.of(profile.trust()).title(), left + WIDTH - 12 - font.width(TrustLevel.of(profile.trust()).title()),
                    top + 12, GuardianGui.VIOLET, false);
        }
        int y = top + 50;
        switch (tab) {
            case 0 -> bond(graphics, profile, y);
            case 1 -> quests(graphics, profile, y);
            default -> memories(graphics, profile, y);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void bond(GuiGraphics graphics, Profile profile, int y) {
        int x = left + 12;
        if (profile.mode() != WorldMode.PEACE || !profile.met()) {
            String state = profile.mode() == WorldMode.WAR ? "mode.war" : profile.mode() == WorldMode.SLAIN ? "mode.slain" : "stranger";
            GuardianGui.wrapped(graphics, font, Component.translatable("gui.enderguardian." + state), x, y, WIDTH - 24, GuardianGui.MUTED);
            return;
        }
        GuardianGui.trustBar(graphics, x, y, WIDTH - 24, 10, profile.trust());
        TrustLevel level = TrustLevel.of(profile.trust());
        graphics.drawString(font, Component.translatable("gui.enderguardian.trust", profile.trust()), x, y + 14, GuardianGui.TEXT, false);
        if (level != TrustLevel.GUARDIAN) {
            Component next = Component.translatable("gui.enderguardian.next", TrustLevel.values()[level.ordinal() + 1].start());
            graphics.drawString(font, next, left + WIDTH - 12 - font.width(next), y + 14, GuardianGui.MUTED, false);
        }
        y += 29;
        for (TrustLevel each : TrustLevel.values()) {
            boolean reached = level.atLeast(each);
            graphics.fill(x, y + 1, x + 5, y + 6, reached ? GuardianGui.GOLD : 0xFF3A2A50);
            graphics.drawString(font, each.title(), x + 10, y, each == level ? GuardianGui.GOLD : reached ? GuardianGui.TEXT : GuardianGui.MUTED, false);
            y = GuardianGui.wrapped(graphics, font, Component.translatable("level.enderguardian." + each.ordinal() + ".info"), x + 84, y, WIDTH - 24 - 84,
                    reached ? GuardianGui.TEXT : 0xFF6F6484) + 3;
        }
    }

    private void quests(GuiGraphics graphics, Profile profile, int y) {
        int x = left + 12;
        if (profile.quests().isEmpty()) {
            y = GuardianGui.wrapped(graphics, font, Component.translatable("gui.enderguardian.no_quests"), x, y, WIDTH - 24, GuardianGui.MUTED);
        }
        for (Profile.Entry quest : profile.quests()) {
            boolean ready = quest.value() >= quest.count();
            Component progress = Component.literal(quest.value() + " / " + quest.count());
            graphics.drawString(font, quest.title(), x, y, GuardianGui.GOLD, false);
            graphics.drawString(font, progress, left + WIDTH - 12 - font.width(progress), y, ready ? GuardianGui.GREEN : GuardianGui.TEXT, false);
            y = GuardianGui.wrapped(graphics, font, ready ? Component.translatable("gui.enderguardian.ready") : quest.goal(), x, y + 11, WIDTH - 24,
                    ready ? GuardianGui.GREEN : GuardianGui.TEXT) + 7;
        }
        graphics.drawString(font, Component.translatable("gui.enderguardian.completed", profile.completed()), x, top + HEIGHT - 19, GuardianGui.MUTED, false);
    }

    private void memories(GuiGraphics graphics, Profile profile, int y) {
        int x = left + 12;
        for (int i = 1; i <= MemoryStoneBlock.MEMORIES; i++) {
            boolean known = profile.memories() >= i;
            y = GuardianGui.wrapped(graphics, font, known ? VoicePlayer.text("memory_" + i + ".1") : Component.translatable(
                    "gui.enderguardian.memory_unknown"), x, y, WIDTH - 24, known ? GuardianGui.TEXT : 0xFF6F6484) + 5;
        }
        graphics.drawString(font, Component.translatable("gui.enderguardian.memories", profile.memories()), x, top + HEIGHT - 19, GuardianGui.MUTED, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
