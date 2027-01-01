package com.bandits.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.resource.PathPackResources;

/**
 * The folder "bandit_pack" of this mod, and dead bandits in place of the skeleton decorations of Realm RPG. Those pictures are put together while
 * the game loads: the body comes from here, the arrows, cacti and chests from the files of that mod, which stay where they are.
 */
final class BanditResources extends PathPackResources {
    private static final String REALM = "realmrpg_skeletons";
    private static final String FOLDER = "textures/block/";
    private final Path root;
    private final Path realm;

    BanditResources(String id, Path root) {
        super(id, true, root);
        this.root = root;
        var file = ModList.get().getModFileById(REALM);
        this.realm = file == null ? null : file.getFile().findResource("assets", REALM, "textures", "block");
    }

    @Override
    protected Path resolve(String... paths) {
        Path path = root;
        for (String name : paths) {
            path = path.resolve(name);
        }
        return path;
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        Set<String> all = new HashSet<>(super.getNamespaces(type));
        if (realm != null && type == PackType.CLIENT_RESOURCES) {
            all.add(REALM);
        }
        return all;
    }

    @Override
    public IoSupplier<InputStream> getResource(PackType type, ResourceLocation location) {
        IoSupplier<InputStream> own = super.getResource(type, location);
        if (own != null || realm == null || type != PackType.CLIENT_RESOURCES || !location.getNamespace().equals(REALM) || !location.getPath().startsWith(FOLDER)) {
            return own;
        }
        String name = location.getPath().substring(FOLDER.length());
        return isBody(name) && Files.exists(realm.resolve(name)) ? () -> dress(name) : null;
    }

    @Override
    public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
        super.listResources(type, namespace, path, output);
        if (realm == null || type != PackType.CLIENT_RESOURCES || !namespace.equals(REALM) || !(FOLDER.startsWith(path + "/") || FOLDER.equals(path + "/"))) {
            return;
        }
        try (Stream<Path> files = Files.list(realm)) {
            files.map(f -> f.getFileName().toString()).filter(BanditResources::isBody)
                    .forEach(name -> output.accept(new ResourceLocation(REALM, FOLDER + name), () -> dress(name)));
        } catch (IOException e) {
            com.mojang.logging.LogUtils.getLogger().error("Cannot list the decorations of Realm RPG", e);
        }
    }

    private static boolean isBody(String name) {
        return name.endsWith(".png") && name.contains("skeleton") && !name.contains("_base") && !name.contains("seagrass") && !name.contains("_ice") && !name.contains("_water.");
    }

    private static String clothes(String name) {
        if (name.matches("(snow|powder_snow|winter|waterdrop).*")) {
            return "snow";
        }
        if (name.matches("(cactus|dusty|explorer).*")) {
            return "desert";
        }
        if (name.matches("(swimmer|trident).*")) {
            return "river";
        }
        if (name.matches("(burnt|fungus|thief|melted|dragon).*")) {
            return "dark";
        }
        return "common" + (1 + Math.floorMod(name.hashCode(), 3));
    }

    private InputStream dress(String name) throws IOException {
        try (InputStream theirs = Files.newInputStream(realm.resolve(name));
             InputStream ours = Files.newInputStream(root.resolve("assets/bandits/textures/dead/" + clothes(name) + ".png"));
             NativeImage image = NativeImage.read(theirs); NativeImage body = NativeImage.read(ours)) {
            if (image.getWidth() != 64 && image.getWidth() != 32 || image.getHeight() < 32) {
                return new ByteArrayInputStream(image.asByteArray());
            }
            // animated pictures have their steps below each other
            for (int top = 0; top + 32 <= image.getHeight(); top += 64) {
                boolean head = false;
                for (int x = 8; x < 16; x++) {
                    head |= alpha(image.getPixelRGBA(x, top + 12)) > 0;
                }
                for (int y = 0; y < 32; y++) {
                    int width = y < 16 ? 32 : image.getWidth() == 32 ? 16 : 56;
                    for (int x = 0; x < width; x++) {
                        int old = image.getPixelRGBA(x, top + y);
                        boolean thing = alpha(old) > 0 && colourful(old);
                        boolean arrow = x >= 40 && y >= 16;
                        if (!thing && !(y < 16 && !head) && !arrow) {
                            image.setPixelRGBA(x, top + y, body.getPixelRGBA(x, y));
                        }
                    }
                }
            }
            return new ByteArrayInputStream(image.asByteArray());
        }
    }

    private static int alpha(int abgr) {
        return abgr >>> 24;
    }

    /** Bones are grey. Moss, crystals, blossoms and corals are not. */
    private static boolean colourful(int abgr) {
        int b = abgr >> 16 & 255;
        int g = abgr >> 8 & 255;
        int r = abgr & 255;
        int most = Math.max(r, Math.max(g, b));
        int least = Math.min(r, Math.min(g, b));
        return most > 40 && (most - least) * 10 > most * 3;
    }
}
