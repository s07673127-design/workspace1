package com.bandits.client;

import com.bandits.Bandits;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.client.renderer.entity.IronGolemRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

/** The pictures and sounds of this mod, as resource packs that are always on top and cannot be switched off. */
public final class AlwaysOn {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation CLAY_GOLEM = new ResourceLocation("takesapillage", "clay_golem");

    private AlwaysOn() {}

    public static void addPacks(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) {
            return;
        }
        var file = ModList.get().getModFileById(Bandits.MOD_ID).getFile();
        Path root = file.findResource("bandit_pack");
        add(event, "bandits", "Bandits", id -> new BanditResources(id, root));
        Path girl = ironGirl();
        if (girl != null) {
            add(event, "bandits_iron_girl", "Iron Girl", id -> Files.isDirectory(girl) ? new BanditResources(id, girl) : new FilePackResources(id, girl.toFile(), true));
            // She also gets the voice and the armour of a knight.
            add(event, "bandits_iron_girl_voice", "Iron Girl: voice", id -> new BanditResources(id, file.findResource("girl_pack")));
            LOGGER.info("Iron golems look like the pack {}", girl.getFileName());
        }
    }

    /**
     * "It Takes a Pillage" turns many iron golems of villages into clay golems of its own (half of them on normal, all on hard). They are made of
     * clay with the shape of an iron golem, and no resource pack can reach their model, so the painter of the iron golems takes them over.
     */
    public static void clayGolems(EntityRenderersEvent.RegisterRenderers event) {
        if (ironGirl() != null && ForgeRegistries.ENTITY_TYPES.containsKey(CLAY_GOLEM)) {
            @SuppressWarnings("unchecked")
            EntityType<? extends IronGolem> golem = (EntityType<? extends IronGolem>) ForgeRegistries.ENTITY_TYPES.getValue(CLAY_GOLEM);
            event.registerEntityRenderer(golem, IronGolemRenderer::new);
        }
    }

    private static void add(AddPackFindersEvent event, String id, String title, Pack.ResourcesSupplier resources) {
        Pack.Info info = Pack.readPackInfo(id, resources);
        if (info == null) {
            LOGGER.error("The resource pack {} cannot be read", id);
            return;
        }
        event.addRepositorySource(packs -> packs.accept(
                Pack.create(id, Component.literal(title), true, resources, info, PackType.CLIENT_RESOURCES, Pack.Position.TOP, true, PackSource.BUILT_IN)));
    }

    /**
     * "Iron Girl" belongs to Pitonixrex, so the published mod does not contain it. Its file in the folder "resourcepacks" is enough; nobody has to switch
     * it on. Who has it may also put its contents into the folder "iron_girl" of this mod's own file.
     */
    private static Path ironGirl() {
        Path folder = FMLPaths.GAMEDIR.get().resolve("resourcepacks");
        if (Files.isDirectory(folder)) {
            try (Stream<Path> files = Files.list(folder)) {
                Path found = files.filter(f -> {
                    String name = f.getFileName().toString().toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
                    return name.endsWith("zip") && name.contains("irongirl") && !name.contains("sounds");
                }).sorted().findFirst().orElse(null);
                if (found != null) {
                    return found;
                }
            } catch (IOException e) {
                LOGGER.error("Cannot look into the folder resourcepacks", e);
            }
        }
        Path inside = ModList.get().getModFileById(Bandits.MOD_ID).getFile().findResource("iron_girl");
        return Files.exists(inside.resolve("pack.mcmeta")) ? inside : null;
    }
}
