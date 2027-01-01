package com.bandits.client;

import java.nio.file.Path;
import net.minecraftforge.resource.PathPackResources;

/** The folder "bandit_pack" of this mod. The skeleton decorations of Realm RPG keep their own pictures. */
final class BanditResources extends PathPackResources {
    private final Path root;

    BanditResources(String id, Path root) {
        super(id, true, root);
        this.root = root;
    }

    @Override
    protected Path resolve(String... paths) {
        Path path = root;
        for (String name : paths) {
            path = path.resolve(name);
        }
        return path;
    }
}
