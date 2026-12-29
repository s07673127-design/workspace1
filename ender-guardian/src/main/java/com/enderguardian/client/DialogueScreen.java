package com.enderguardian.client;

import com.enderguardian.config.ClientConfig;
import com.enderguardian.dialogue.DialogueView;
import com.enderguardian.network.GuardianNetwork;
import com.enderguardian.trust.TrustLevel;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Conversation. The window stays at the bottom, so that she herself is the picture. Answers also have number keys. */
final class DialogueScreen extends Screen {
    private static final int WIDTH = 344;
    private static final int ROW = 17;
    private static final float LETTERS_PER_TICK = 1.4F;
    private static final int TURN_TIME = 24;

    private DialogueView view;
    private int left;
    private int top;
    private int tall;
    private int textHeight;
    private int age;
    private int turning = TURN_TIME;
    private boolean closed;

    DialogueScreen(DialogueView view) {
        super(view.speaker());
        this.view = view;
    }

    void update(DialogueView next) {
        if (next.options().isEmpty()) {
            closed = true;
            super.onClose();
            return;
        }
        if (!next.line().equals(view.line())) {
            age = 0;
        }
        view = next;
        rebuildWidgets();
    }

    @Override
    protected void init() {
        List<DialogueView.Option> options = view.options();
        int inner = WIDTH - 24;
        textHeight = (font.split(VoicePlayer.text(view.line()), inner).size()
                + view.details().stream().mapToInt(line -> font.split(line, inner).size()).sum()) * 10 + (view.details().isEmpty() ? 0 : 4);
        boolean columns = options.size() > 4;
        int rows = columns ? (options.size() + 1) / 2 : options.size();
        tall = 26 + textHeight + 6 + rows * ROW + 9;
        left = (width - WIDTH) / 2;
        top = Math.max(2, height - tall - 6);
        int wide = columns ? (inner - 4) / 2 : inner;
        for (int i = 0; i < options.size(); i++) {
            DialogueView.Option option = options.get(i);
            int answer = i;
            int color = switch (option.style()) {
                case NORMAL -> GuardianGui.TEXT;
                case QUEST -> GuardianGui.GOLD;
                case HOSTILE -> GuardianGui.RED;
                case QUIET -> GuardianGui.MUTED;
            };
            addRenderableWidget(new GuardianGui.Button(left + 12 + (columns ? i % 2 * (wide + 4) : 0),
                    top + 32 + textHeight + (columns ? i / 2 : i) * ROW, wide, ROW - 2,
                    Component.literal((i + 1) + ". ").append(option.label()), color, () -> GuardianNetwork.answer(answer)));
        }
    }

    @Override
    public void tick() {
        age++;
        Entity dragon = minecraft == null || minecraft.level == null ? null : minecraft.level.getEntity(view.entity());
        if (dragon == null || minecraft.player == null || !minecraft.player.isAlive()) {
            onClose();
        } else if (turning > 0 && ClientConfig.TURN_VIEW.get() && minecraft.player.getVehicle() != dragon) {
            turning--;
            Vec3 to = dragon.position().add(0.0, 4.9, 0.0).subtract(minecraft.player.getEyePosition());
            float yaw = (float) Math.toDegrees(Mth.atan2(-to.x, to.z));
            float pitch = (float) -Math.toDegrees(Mth.atan2(to.y, to.horizontalDistance()));
            minecraft.player.setYRot(minecraft.player.getYRot() + Mth.wrapDegrees(yaw - minecraft.player.getYRot()) * 0.18F);
            minecraft.player.setXRot(minecraft.player.getXRot() + (pitch - minecraft.player.getXRot()) * 0.18F);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        GuardianGui.panel(graphics, left, top, WIDTH, tall);
        graphics.drawString(font, view.speaker(), left + 12, top + 9, GuardianGui.GOLD, true);
        Component level = TrustLevel.of(view.trust()).title();
        graphics.drawString(font, level, left + WIDTH - 118 - font.width(level), top + 9, GuardianGui.MUTED, false);
        GuardianGui.trustBar(graphics, left + WIDTH - 112, top + 9, 100, 7, view.trust());
        Component mood = GuardianGui.mood(minecraft.level == null ? null : minecraft.level.getEntity(view.entity()));
        graphics.drawString(font, mood, left + 20 + font.width(view.speaker()), top + 9, GuardianGui.VIOLET, false);
        int y = top + 25;
        int[] visible = {(int) ((age + partialTick) * LETTERS_PER_TICK)};
        List<FormattedCharSequence> lines = new ArrayList<>(font.split(VoicePlayer.text(view.line()), WIDTH - 24));
        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, sink -> line.accept((index, style, letter) -> visible[0]-- > 0 && sink.accept(index, style, letter)),
                    left + 12, y, GuardianGui.TEXT, false);
            y += 10;
        }
        y += 4;
        for (int i = 0; i < view.details().size(); i++) {
            y = GuardianGui.wrapped(graphics, font, view.details().get(i), left + 12, y, WIDTH - 24, i == 0 ? GuardianGui.VIOLET : GuardianGui.GREEN);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        int answer = key - GLFW.GLFW_KEY_1;
        if (answer >= 0 && answer < Math.min(9, view.options().size())) {
            GuardianNetwork.answer(answer);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void onClose() {
        if (!closed) {
            closed = true;
            GuardianNetwork.answer(-1);
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
