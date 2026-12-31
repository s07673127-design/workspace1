package com.wildcrown.guide.client;

import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.wildcrown.guide.GuideText;
import com.wildcrown.guide.WildcrownGuide;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/** The guide in one language, with the chapters whose mods are installed. */
final class GuideBook {
    static final String ANIMAL = "animal/";

    record Page(String id, ItemStack icon, String title, String opens, List<String> lines) {}

    record Section(String id, ItemStack icon, String title, List<Page> pages) {}

    final List<Section> sections = new ArrayList<>();

    static GuideBook load(String name, String language) {
        GuideBook book = new GuideBook();
        ResourceManager resources = Minecraft.getInstance().getResourceManager();
        try (BufferedReader reader = resources.openAsReader(new ResourceLocation(WildcrownGuide.ID, "guide/" + name + language + ".txt"))) {
            for (GuideText.Section section : GuideText.parse(reader.lines().toList())) {
                List<Page> pages = new ArrayList<>();
                for (GuideText.Chapter chapter : section.chapters()) {
                    if (!chapter.needs().isEmpty() && !ModList.get().isLoaded(chapter.needs())) {
                        continue;
                    }
                    pages.add(new Page(chapter.id(), icon(chapter.icon()), chapter.title(), chapter.opens(), chapter.lines()));
                    if (chapter.animals()) {
                        pages.addAll(animals(resources, language));
                    }
                }
                if (!pages.isEmpty()) {
                    book.sections.add(new Section(section.id(), icon(section.icon()), section.title(), pages));
                }
            }
        } catch (IOException e) {
            LogUtils.getLogger().error("The guide in {} cannot be read", language, e);
        }
        return book;
    }

    private static List<Page> animals(ResourceManager resources, String language) {
        JsonObject names = new JsonObject();
        for (String each : List.of("en_us", language)) {
            try (BufferedReader reader = resources.openAsReader(new ResourceLocation("alexsmobs", "lang/" + each + ".json"))) {
                GsonHelper.parse(reader).entrySet().forEach(entry -> names.add(entry.getKey(), entry.getValue()));
            } catch (IOException | RuntimeException e) {
                LogUtils.getLogger().warn("Names of Alex's Mobs in {} cannot be read: {}", each, e.toString());
            }
        }
        List<Page> pages = new ArrayList<>();
        String folder = "book/animal_dictionary/" + language;
        for (Map.Entry<ResourceLocation, Resource> entry : resources.listResources(folder, id -> id.getNamespace().equals("alexsmobs")
                && id.getPath().endsWith(".txt")).entrySet()) {
            String path = entry.getKey().getPath();
            String animal = path.substring(folder.length() + 1, path.length() - 4);
            if (animal.equals("root")) {
                continue;
            }
            try (BufferedReader reader = entry.getValue().openAsReader()) {
                String text = String.join("\n", reader.lines().toList());
                String title = GsonHelper.getAsString(names, "entity.alexsmobs." + animal, animal.replace('_', ' '));
                pages.add(new Page(ANIMAL + animal, animalIcon(animal), title, "", GuideText.animalPage(text)));
            } catch (IOException e) {
                LogUtils.getLogger().warn("The page {} cannot be read", entry.getKey(), e);
            }
        }
        pages.sort(Comparator.comparing(Page::title));
        return pages;
    }

    private static ItemStack animalIcon(String animal) {
        // The egg of the cave centipede has a shorter name, and the sea bear has none.
        ItemStack egg = icon("alexsmobs:spawn_egg_" + (animal.equals("cave_centipede") ? "centipede" : animal));
        return egg.is(Items.PAPER) ? icon("alexsmobs:animal_dictionary") : egg;
    }

    private static ItemStack icon(String id) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        return new ItemStack(item == null || item == Items.AIR ? Items.PAPER : item);
    }
}
