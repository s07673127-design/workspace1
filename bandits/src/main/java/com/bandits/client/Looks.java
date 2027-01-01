package com.bandits.client;

import com.bandits.Bandits;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/** Which picture a mob wears. Every one keeps its own look, because the choice comes from its id. */
public final class Looks {
    private static final ResourceLocation ARCHER = new ResourceLocation("textures/entity/skeleton/bandit_skeleton.png");
    private static final ResourceLocation WITHER = new ResourceLocation("textures/entity/skeleton/bandit_wither_skeleton.png");
    private static final ResourceLocation[] ARCHERS = variants("minecraft", "optifine/random/entity/skeleton/bandit_skeleton", 2, 20);
    private static final ResourceLocation[] WITHERS = variants("minecraft", "optifine/random/entity/skeleton/bandit_wither_skeleton", 2, 6);
    private static final ResourceLocation[] CANNIBALS = variants(Bandits.MOD_ID, "textures/entity/cannibal/cannibal", 1, 5);
    private static final ResourceLocation[] JUNGLE = variants(Bandits.MOD_ID, "textures/entity/jungle/jungle", 1, 3);

    private Looks() {}

    private static ResourceLocation[] variants(String namespace, String path, int first, int last) {
        ResourceLocation[] all = new ResourceLocation[last - first + 1];
        for (int i = first; i <= last; i++) {
            all[i - first] = new ResourceLocation(namespace, path + i + ".png");
        }
        return all;
    }

    private static int pick(Entity entity, int count) {
        return Math.floorMod(entity.getUUID().hashCode() * 31, count);
    }

    public static ResourceLocation of(Entity entity, ResourceLocation usual) {
        ResourceLocation id = EntityType.getKey(entity.getType());
        switch (id.getNamespace()) {
            case "dwarfs_tyranny" -> {
                return dwarf(entity, id.getPath(), usual);
            }
            case "galosphere" -> {
                return CANNIBALS[pick(entity, CANNIBALS.length)];
            }
            case "betternether" -> {
                return JUNGLE[pick(entity, JUNGLE.length)];
            }
            default -> {
                boolean wither = usual.getPath().contains("wither_skeleton");
                ResourceLocation[] more = wither ? WITHERS : ARCHERS;
                int i = pick(entity, more.length + 1);
                return i == more.length ? wither ? WITHER : ARCHER : more[i];
            }
        }
    }

    private static ResourceLocation dwarf(Entity entity, String path, ResourceLocation usual) {
        String kind = path.substring(path.lastIndexOf('_') + 1);
        int count = switch (kind) {
            case "villager", "guard" -> 3;
            case "blacksmith", "innkeeper", "jeweler" -> 2;
            case "king" -> 1;
            default -> 0;
        };
        return count == 0 ? usual : new ResourceLocation(Bandits.MOD_ID, "textures/entity/dwarf/" + kind + (1 + pick(entity, count)) + ".png");
    }
}
