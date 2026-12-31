package com.wildcrown.guide.client;

import com.wildcrown.guide.GuideText;
import com.wildcrown.guide.WildcrownGuide;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** The open book: the contents on the left leather page, the chapter on the right parchment. */
public final class GuideScreen extends Screen {
    private static final int ROW = 18;
    private static final int LINE = 10;
    private static final int INK = 0xFF3A2817;
    private static final int GOLD = 0xFFE8B84A;

    // Where the reader was; kept until the game is closed.
    @Nullable private static String language;
    private static final Map<String, String> CURRENT = new HashMap<>(Map.of("", "welcome", "peoples_", "peoples_welcome"));
    private static final Set<String> OPEN = new HashSet<>(Set.of("wildcrown", "peoples_start"));

    private record Row(@Nullable GuideBook.Section section, @Nullable GuideBook.Page page) {}

    private record Line(FormattedCharSequence text, int indent, int color, boolean point) {}

    /** What the names of its text files start with. */
    private final String name;
    private final InteractionHand hand;
    private GuideBook book = new GuideBook();
    private final List<Row> rows = new ArrayList<>();
    private final List<Line> lines = new ArrayList<>();
    @Nullable private GuideBook.Page page;
    private int left;
    private int top;
    private int bookWidth;
    private int bookHeight;
    private int listWidth;
    private double listScroll;
    private double textScroll;
    private boolean dragging;

    private GuideScreen(String name, InteractionHand hand) {
        super(Component.translatable(name.isEmpty() ? "item.wildcrownguide.guide" : "item.wildcrownguide.peoples"));
        this.name = name;
        this.hand = hand;
    }

    public static void open(String name, InteractionHand hand, @Nullable String animal) {
        GuideScreen screen = new GuideScreen(name, hand);
        Minecraft minecraft = Minecraft.getInstance();
        if (language == null) {
            language = minecraft.getLanguageManager().getSelected().equals("ru_ru") ? "ru_ru" : "en_us";
        }
        screen.book = GuideBook.load(name, language);
        if (animal != null) {
            screen.find(animal);
        }
        minecraft.setScreen(screen);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
    }

    /** The page of an animal; parts such as "bone_serpent_part" and "centipede_head" belong to the page of the whole animal. */
    private void find(String entity) {
        GuideBook.Page best = null;
        String whole = entity.replaceAll("_(part|head|body|tail)$", "");
        for (GuideBook.Section section : book.sections) {
            for (GuideBook.Page each : section.pages()) {
                if (each.id().startsWith(GuideBook.ANIMAL)) {
                    String animal = each.id().substring(GuideBook.ANIMAL.length());
                    if (animal.equals(entity) || animal.equals(whole) || best == null && animal.endsWith("_" + whole)) {
                        best = each;
                    }
                }
            }
        }
        if (best != null) {
            CURRENT.put(name, best.id());
        }
    }

    @Override
    protected void init() {
        bookWidth = Math.min(430, width - 12);
        bookHeight = Math.min(250, height - 12);
        left = (width - bookWidth) / 2;
        top = (height - bookHeight) / 2;
        listWidth = Mth.clamp(bookWidth * 36 / 100, 96, 150);
        show(CURRENT.get(name));
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).page == page && page != null) {
                listScroll = Mth.clamp(i * ROW - listHeight() / 2.0, 0, maxListScroll());
            }
        }
    }

    private void show(String id) {
        page = null;
        for (GuideBook.Section section : book.sections) {
            for (GuideBook.Page each : section.pages()) {
                if (each.id().equals(id)) {
                    page = each;
                    OPEN.add(section.id());
                }
            }
        }
        if (page == null && !book.sections.isEmpty()) {
            page = book.sections.get(0).pages().get(0);
        }
        if (page != null) {
            CURRENT.put(name, page.id());
        }
        textScroll = 0;
        layoutText();
        layoutRows();
    }

    private void layoutRows() {
        rows.clear();
        for (GuideBook.Section section : book.sections) {
            rows.add(new Row(section, null));
            if (OPEN.contains(section.id())) {
                section.pages().forEach(each -> rows.add(new Row(null, each)));
            }
        }
        listScroll = Mth.clamp(listScroll, 0, maxListScroll());
    }

    private void layoutText() {
        lines.clear();
        if (page == null) {
            return;
        }
        int room = textWidth();
        if (page.id().startsWith(GuideBook.ANIMAL)) {
            add(Component.literal(page.title()).withStyle(ChatFormatting.BOLD), room, 0, 0xFF7A1F1F, false);
            lines.add(new Line(FormattedCharSequence.EMPTY, 0, INK, false));
        }
        Map<String, String> keys = keys();
        for (String raw : page.lines()) {
            String line = replaceKeys(raw, keys);
            if (line.isEmpty()) {
                lines.add(new Line(FormattedCharSequence.EMPTY, 0, INK, false));
            } else if (line.startsWith("# ")) {
                add(Component.literal(line.substring(2)).withStyle(ChatFormatting.BOLD), room, 0, 0xFF7A1F1F, false);
            } else if (line.startsWith("- ")) {
                add(Component.literal(line.substring(2)), room - 9, 9, INK, true);
            } else {
                add(Component.literal(line), room, 0, INK, false);
            }
        }
    }

    private void add(FormattedText text, int room, int indent, int color, boolean point) {
        boolean first = true;
        for (FormattedCharSequence part : font.split(text, room)) {
            lines.add(new Line(part, indent, color, point && first));
            first = false;
        }
    }

    private static Map<String, String> keys() {
        Map<String, String> keys = new HashMap<>();
        for (KeyMapping key : Minecraft.getInstance().options.keyMappings) {
            keys.put(key.getName(), key.getTranslatedKeyMessage().getString());
        }
        return keys;
    }

    private static String replaceKeys(String line, Map<String, String> keys) {
        Matcher matcher = GuideText.KEY.matcher(line);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(result, Matcher.quoteReplacement("[" + keys.getOrDefault(matcher.group(1), "?") + "]"));
        }
        return matcher.appendTail(result).toString();
    }

    private int listHeight() {
        return bookHeight - 38;
    }

    private int listTop() {
        return top + 28;
    }

    private int textLeft() {
        return left + listWidth + 18;
    }

    private int textTop() {
        return top + 16;
    }

    private int textWidth() {
        return bookWidth - listWidth - 38;
    }

    private int textHeight() {
        return bookHeight - 32 - (original() == null ? 0 : 20);
    }

    private double maxListScroll() {
        return Math.max(0, rows.size() * ROW - listHeight());
    }

    private double maxTextScroll() {
        return Math.max(0, lines.size() * LINE - textHeight());
    }

    @Nullable
    private Item original() {
        if (page == null || page.opens().isEmpty()) {
            return null;
        }
        ResourceLocation id = new ResourceLocation(page.opens());
        return ForgeRegistries.ITEMS.containsKey(id) ? ForgeRegistries.ITEMS.getValue(id) : null;
    }

    private boolean russian() {
        return "ru_ru".equals(language);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int right = left + bookWidth;
        int bottom = top + bookHeight;
        graphics.fill(left - 2, top - 2, right + 2, bottom + 2, 0xFF150C08);
        graphics.fillGradient(left, top, right, bottom, 0xFF5A2320, 0xFF34120F);
        graphics.renderOutline(left + 2, top + 2, bookWidth - 4, bookHeight - 4, 0xFFB8862F);
        renderList(graphics, mouseX, mouseY);
        renderText(graphics, mouseX, mouseY);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderList(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, Component.literal(name.isEmpty() ? "WILDCROWN" : russian() ? "НАРОДЫ" : "PEOPLES").withStyle(ChatFormatting.BOLD), left + 10, top + 11, GOLD);
        int x = left + 8;
        graphics.fill(x, listTop() - 3, x + listWidth, listTop() - 2, 0xFFB8862F);
        graphics.enableScissor(x, listTop(), x + listWidth, listTop() + listHeight());
        for (int i = 0; i < rows.size(); i++) {
            int y = listTop() + i * ROW - (int) listScroll;
            if (y < listTop() - ROW || y > listTop() + listHeight()) {
                continue;
            }
            Row row = rows.get(i);
            boolean hovered = rowAt(mouseX, mouseY) == i;
            boolean selected = row.page != null && row.page == page;
            if (selected || hovered) {
                graphics.fill(x, y, x + listWidth - 5, y + ROW - 1, selected ? 0x66E8B84A : 0x33FFFFFF);
            }
            int indent = row.section == null ? 6 : 0;
            ItemStack icon = row.section == null ? row.page.icon() : row.section.icon();
            graphics.renderItem(icon, x + 1 + indent, y);
            String title = row.section == null ? row.page.title() : row.section.title();
            Style style = row.section == null ? Style.EMPTY : Style.EMPTY.withBold(true);
            int room = listWidth - 27 - indent - (row.section == null ? 0 : 8);
            FormattedText text = FormattedText.of(title, style);
            if (font.width(text) > room) {
                text = FormattedText.composite(font.substrByWidth(text, room - font.width("...")), FormattedText.of("...", style));
            }
            graphics.drawString(font, net.minecraft.locale.Language.getInstance().getVisualOrder(text), x + 20 + indent, y + 4,
                    row.section == null ? 0xFFF1E3C4 : GOLD);
            if (row.section != null) {
                graphics.drawString(font, OPEN.contains(row.section.id()) ? "-" : "+", x + listWidth - 13, y + 4, GOLD);
            }
        }
        graphics.disableScissor();
        bar(graphics, x + listWidth - 3, listTop(), listHeight(), listScroll, maxListScroll(), 0xFFB8862F);
    }

    private void renderText(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = textLeft() - 6;
        int right = left + bookWidth - 8;
        graphics.fill(x - 1, top + 7, right + 1, top + bookHeight - 7, 0xFF241008);
        graphics.fillGradient(x, top + 8, right, top + bookHeight - 8, 0xFFF0E0BC, 0xFFDCC697);
        graphics.fillGradient(x, top + 8, x + 5, top + bookHeight - 8, 0x33402010, 0x33402010);
        graphics.enableScissor(x, textTop(), right, textTop() + textHeight());
        for (int i = 0; i < lines.size(); i++) {
            int y = textTop() + i * LINE - (int) textScroll;
            if (y > textTop() - LINE && y < textTop() + textHeight()) {
                Line line = lines.get(i);
                if (line.point) {
                    graphics.fill(textLeft() + 3, y + 3, textLeft() + 5, y + 5, 0xFF9A6A1E);
                }
                graphics.drawString(font, line.text, textLeft() + line.indent, y, line.color, false);
            }
        }
        graphics.disableScissor();
        bar(graphics, right - 4, textTop(), textHeight(), textScroll, maxTextScroll(), 0xFF9A6A1E);
        boolean hovered = overLanguage(mouseX, mouseY);
        button(graphics, languageX(), top + 8, 20, "RU", hovered || russian(), russian());
        button(graphics, languageX() + 20, top + 8, 20, "EN", hovered || !russian(), !russian());
        if (original() != null) {
            button(graphics, textLeft(), top + bookHeight - 26, textWidth(), originalLabel(), overOriginal(mouseX, mouseY), true);
        }
    }

    private String originalLabel() {
        String needs = page.opens();
        if (needs.startsWith("starcatcher")) {
            return russian() ? "Открыть журнал рыбака" : "Open the angler's journal";
        }
        if (needs.startsWith("alexsmobs")) {
            return russian() ? "Открыть словарь с рисунками" : "Open the dictionary with pictures";
        }
        return russian() ? "Открыть книгу мода (на английском)" : "Open the book of the mod";
    }

    private void button(GuiGraphics graphics, int x, int y, int buttonWidth, String label, boolean light, boolean active) {
        graphics.fill(x, y, x + buttonWidth, y + 15, 0xFF241008);
        graphics.fill(x + 1, y + 1, x + buttonWidth - 1, y + 14, light ? 0xFF8A3A30 : 0xFF4A1A16);
        String fitted = font.plainSubstrByWidth(label, buttonWidth - 4);
        graphics.drawString(font, fitted, x + (buttonWidth - font.width(fitted)) / 2, y + 4, active ? GOLD : 0xFFA88A5A);
    }

    private static void bar(GuiGraphics graphics, int x, int y, int height, double scroll, double max, int color) {
        if (max > 0) {
            int size = (int) Math.max(12, height * height / (height + max));
            int offset = (int) ((height - size) * scroll / max);
            graphics.fill(x, y, x + 2, y + height, 0x44000000);
            graphics.fill(x, y + offset, x + 2, y + offset + size, color);
        }
    }

    private int languageX() {
        return left + 8 + listWidth - 40;
    }

    private boolean overLanguage(double x, double y) {
        return x >= languageX() && x < languageX() + 40 && y >= top + 8 && y < top + 23;
    }

    private boolean overOriginal(double x, double y) {
        int buttonTop = top + bookHeight - 26;
        return original() != null && x >= textLeft() && x < textLeft() + textWidth() && y >= buttonTop && y < buttonTop + 15;
    }

    private boolean overList(double x) {
        return x < textLeft() - 6;
    }

    private int rowAt(double x, double y) {
        if (x < left + 8 || x >= left + 8 + listWidth - 5 || y < listTop() || y >= listTop() + listHeight()) {
            return -1;
        }
        int row = (int) ((y - listTop() + listScroll) / ROW);
        return row < rows.size() ? row : -1;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) {
            return super.mouseClicked(x, y, button);
        }
        if (overLanguage(x, y)) {
            language = russian() ? "en_us" : "ru_ru";
            book = GuideBook.load(name, language);
            show(CURRENT.get(name));
            click();
            return true;
        }
        if (overOriginal(x, y)) {
            click();
            openOriginal();
            return true;
        }
        int row = rowAt(x, y);
        if (row >= 0) {
            Row clicked = rows.get(row);
            if (clicked.section != null) {
                if (!OPEN.remove(clicked.section.id())) {
                    OPEN.add(clicked.section.id());
                }
                layoutRows();
            } else {
                show(clicked.page.id());
            }
            click();
            return true;
        }
        dragging = x >= left + bookWidth - 16 && x < left + bookWidth - 6 && maxTextScroll() > 0;
        return dragging || super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dragX, double dragY) {
        if (dragging) {
            textScroll = Mth.clamp((y - textTop()) / textHeight(), 0, 1) * maxTextScroll();
            return true;
        }
        return super.mouseDragged(x, y, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        dragging = false;
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        if (overList(x)) {
            listScroll = Mth.clamp(listScroll - amount * ROW * 2, 0, maxListScroll());
        } else {
            textScroll = Mth.clamp(textScroll - amount * LINE * 3, 0, maxTextScroll());
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP) {
            List<GuideBook.Page> pages = book.sections.stream().flatMap(section -> section.pages().stream()).toList();
            int next = pages.indexOf(page) + (key == GLFW.GLFW_KEY_DOWN ? 1 : -1);
            if (next >= 0 && next < pages.size()) {
                show(pages.get(next).id());
                for (int i = 0; i < rows.size(); i++) {
                    if (rows.get(i).page == page) {
                        listScroll = Mth.clamp(listScroll, Math.max(0, (i + 1) * ROW - listHeight()), i * ROW);
                    }
                }
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_PAGE_DOWN || key == GLFW.GLFW_KEY_PAGE_UP) {
            int step = (textHeight() - LINE) * (key == GLFW.GLFW_KEY_PAGE_DOWN ? 1 : -1);
            textScroll = Mth.clamp(textScroll + step, 0, maxTextScroll());
            return true;
        }
        if (minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    /** The original books are items without a public way in; each opens by being used, some on the client and some from the server. */
    private void openOriginal() {
        Item item = original();
        if (item == null || minecraft.player == null || minecraft.level == null) {
            return;
        }
        ResourceLocation id = new ResourceLocation(page.opens());
        minecraft.setScreen(null);
        item.use(minecraft.level, minecraft.player, hand);
        WildcrownGuide.CHANNEL.sendToServer(new WildcrownGuide.OpenOriginal(id, hand));
    }

    private void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
