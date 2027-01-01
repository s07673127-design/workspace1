package com.wildcrownpeoples.client;

import com.wildcrownpeoples.WildcrownPeoples;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.wildcrownpeoples.Talk;
import com.wildcrownpeoples.entity.Member;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** The window of a leader or an elf. The game goes on meanwhile. */
public final class TalkScreen extends Screen {
    private static boolean drawing;

    private static final int WIDTH = 300;
    private final Talk.Open talk;
    private final Member member;
    private List<FormattedCharSequence> lines = List.of();
    private int left;
    private int top;
    private int height2;

    private TalkScreen(Talk.Open talk, Member member) {
        super(member.getDisplayName());
        this.talk = talk;
        this.member = member;
    }

    public static void open(Talk.Open talk) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && minecraft.level.getEntity(talk.entity()) instanceof Member member) {
            minecraft.setScreen(new TalkScreen(talk, member));
        }
    }

    @Override
    protected void init() {
        int wide = Math.min(WIDTH, width - 20);
        lines = font.split(talk.text(), wide - 90);
        height2 = Math.max(120, 50 + lines.size() * 11 + talk.answers().size() * 24);
        left = (width - wide) / 2;
        top = Math.max(5, (height - height2) / 2);
        int y = top + height2 - talk.answers().size() * 24 - 6;
        for (int i = 0; i < talk.answers().size(); i++) {
            int number = i;
            addRenderableWidget(Button.builder(talk.answers().get(i), button -> {
                Talk.send(new Talk.Answer(talk.entity(), number));
                onClose();
            }).bounds(left + 78, y + i * 24, wide - 88, 20).build());
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int right = width - left;
        graphics.fillGradient(left, top, right, top + height2, 0xF0201A14, 0xF0100C08);
        graphics.renderOutline(left, top, right - left, height2, 0xFFB08A4A);
        graphics.drawString(font, title, left + 78, top + 10, 0xFFE7B95A);
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawString(font, lines.get(i), left + 78, top + 28 + i * 11, 0xFFF0E8D8);
        }
        drawing = true;
        try {
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, left + 40, top + 104, 42, left + 40 - mouseX, top + 40 - mouseY, member);
        } finally {
            drawing = false;
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void tick() {
        if (!member.isAlive() || minecraft == null || minecraft.player == null || member.distanceToSqr(minecraft.player) > 32 * 32) {
            onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** The name stands beside the picture already. */
    @Mod.EventBusSubscriber(modid = WildcrownPeoples.ID, value = Dist.CLIENT)
    static final class Names {
        private Names() {
        }

        @SubscribeEvent
        public static void onName(RenderNameTagEvent event) {
            if (drawing) {
                event.setResult(Event.Result.DENY);
            }
        }
    }
}
