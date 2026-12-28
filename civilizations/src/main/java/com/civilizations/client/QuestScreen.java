package com.civilizations.client;

import com.civilizations.network.CivNetwork;
import com.civilizations.quest.QuestView;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/** The quests of an Elder. */
final class QuestScreen extends TalkScreen {
    private static final int WIDTH = 330;
    private static final int HEIGHT = 212;
    private static final int LIST_WIDTH = 112;
    private static final int DETAIL_X = LIST_WIDTH + 20;
    private static final int DETAIL_WIDTH = WIDTH - DETAIL_X - 14;

    private final CivNetwork.QuestBoardPacket board;
    private int selected;
    private int left;
    private int top;

    QuestScreen(CivNetwork.QuestBoardPacket board, @Nullable ResourceLocation select) {
        super(Component.translatable("screen.civilizations.quests", board.name()), board.entity(), board.civilization());
        this.board = board;
        for (int i = 0; i < board.quests().size(); i++) {
            if (board.quests().get(i).id().equals(select)) {
                selected = i;
            }
        }
    }

    @Nullable
    ResourceLocation selectedId() {
        return board.quests().isEmpty() ? null : board.quests().get(selected).id();
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = Math.max(2, (height - HEIGHT) / 2);
        List<QuestView> quests = board.quests();
        for (int i = 0; i < quests.size(); i++) {
            int index = i;
            CivButton button = new CivButton(texture, left + 12, top + 34 + i * 22, LIST_WIDTH, 20, quests.get(i).title(),
                    stateColor(quests.get(i).state()), () -> {
                selected = index;
                rebuildWidgets();
            });
            button.selected = i == selected;
            addRenderableWidget(button);
        }
        int y = top + HEIGHT - 32;
        addRenderableWidget(new CivButton(texture, left + WIDTH - 82, y, 68, 20, Component.translatable("option.civilizations.back"),
                CivGui.MUTED, this::onClose));
        if (!quests.isEmpty()) {
            QuestView quest = quests.get(selected);
            String action = switch (quest.state()) {
                case READY -> "complete";
                case AVAILABLE -> "accept";
                case ACTIVE -> "abandon";
                default -> null;
            };
            if (action != null) {
                addRenderableWidget(new CivButton(texture, left + DETAIL_X, y, DETAIL_WIDTH - 72, 20,
                        Component.translatable("option.civilizations.quest_" + action), action.equals("abandon") ? CivGui.BAD : CivGui.GOOD,
                        () -> CivNetwork.chooseQuest(entityId, quest.id(), action)));
            }
        }
    }

    static int stateColor(QuestView.State state) {
        return switch (state) {
            case READY -> CivGui.GOOD;
            case ACTIVE -> 0xFFFFD36B;
            case AVAILABLE -> CivGui.TEXT;
            default -> 0xFF8C8292;
        };
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        CivGui.panel(graphics, texture, left, top, WIDTH, HEIGHT);
        graphics.drawCenteredString(font, title, left + WIDTH / 2, top + 12, CivGui.accent(civilization));
        CivGui.divider(graphics, texture, left + 30, top + 23, WIDTH - 60);
        ItemStack hovered = ItemStack.EMPTY;
        if (board.quests().isEmpty()) {
            CivGui.wrapped(graphics, font, Component.translatable("screen.civilizations.quests.none"), left + 24, top + 50, WIDTH - 48, CivGui.TEXT);
        } else {
            hovered = renderDetails(graphics, board.quests().get(selected), mouseX, mouseY);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        if (!hovered.isEmpty()) {
            graphics.renderTooltip(font, hovered, mouseX, mouseY);
        }
    }

    private ItemStack renderDetails(GuiGraphics graphics, QuestView quest, int mouseX, int mouseY) {
        int x = left + DETAIL_X;
        int bottom = top + HEIGHT - 36;
        CivGui.inset(graphics, texture, x - 4, top + 32, DETAIL_WIDTH + 8, HEIGHT - 68);
        CivGui.fitted(graphics, font, quest.title(), x, top + 37, DETAIL_WIDTH, CivGui.accent(civilization));
        CivGui.fitted(graphics, font, Component.translatable("quest_state.civilizations." + quest.state().name().toLowerCase(Locale.ROOT),
                quest.requiredReputation()), x, top + 48, DETAIL_WIDTH, stateColor(quest.state()));
        int y = CivGui.wrapped(graphics, font, quest.description(), x, top + 60, DETAIL_WIDTH, CivGui.TEXT) + 3;
        for (QuestView.Goal goal : quest.goals()) {
            boolean done = goal.progress() >= goal.count();
            CivGui.fitted(graphics, font, Component.literal(done ? "✔ " : "• ").append(goal.description())
                    .append(" " + goal.progress() + "/" + goal.count()), x, y, DETAIL_WIDTH, done ? CivGui.GOOD : 0xFFFFD36B);
            y += 11;
        }
        ItemStack hovered = ItemStack.EMPTY;
        int itemX = x;
        int itemY = bottom - 19;
        for (ItemStack reward : quest.rewards()) {
            CivGui.slot(graphics, texture, itemX, itemY);
            graphics.renderItem(reward, itemX + 1, itemY + 1);
            graphics.renderItemDecorations(font, reward, itemX + 1, itemY + 1);
            if (mouseX >= itemX && mouseX < itemX + 18 && mouseY >= itemY && mouseY < itemY + 18) {
                hovered = reward;
            }
            itemX += 19;
        }
        CivGui.fitted(graphics, font, Component.translatable("screen.civilizations.quests.reward",
                String.format(Locale.ROOT, "%.0f", quest.reputation()), quest.experience()), itemX + 3, itemY + 5,
                x + DETAIL_WIDTH - itemX - 3, CivGui.GOOD);
        return hovered;
    }
}
