package com.bandits.client;

import com.bandits.Bandits;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

/** The pictures and sounds of this mod, as resource packs that are always on top and cannot be switched off. */
public final class AlwaysOn {
    private static final Logger LOGGER = LogUtils.getLogger();

    private AlwaysOn() {}

    public static void addPacks(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) {
            return;
        }
        Path root = ModList.get().getModFileById(Bandits.MOD_ID).getFile().findResource("bandit_pack");
        add(event, "bandits", "Bandits", id -> new BanditResources(id, root));
        Path girl = ironGirl();
        if (girl != null) {
            add(event, "bandits_iron_girl", "Iron Girl", id -> new FilePackResources(id, girl.toFile(), true));
            LOGGER.info("Iron golems look like the pack {}", girl.getFileName());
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

    /** "Iron Girl" belongs to Pitonixrex, so it is not inside this mod. Its file in the folder "resourcepacks" is enough; nobody has to switch it on. */
    private static Path ironGirl() {
        Path folder = FMLPaths.GAMEDIR.get().resolve("resourcepacks");
        if (!Files.isDirectory(folder)) {
            return null;
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(f -> {
                String name = f.getFileName().toString().toLowerCase(Locale.ROOT);
                return name.endsWith(".zip") && name.replaceAll("[^a-z]", "").contains("irongirl");
            }).sorted().findFirst().orElse(null);
        } catch (IOException e) {
            LOGGER.error("Cannot look into the folder resourcepacks", e);
            return null;
        }
    }
}
