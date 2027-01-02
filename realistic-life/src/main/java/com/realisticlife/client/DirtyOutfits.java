package com.realisticlife.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.realisticlife.RealisticLife;
import com.realisticlife.clothing.Contamination;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** MCA's outfits with the same earthy stains as the clothing of this mod. Each picture is painted once, when first needed. */
final class DirtyOutfits {
    static final String FOLDER = "dirty_outfit/";
    private static final float[] COVER = {0.0F, 0.15F, 0.36F, 0.62F, 0.92F};
    private static final float[] STRENGTH = {0.0F, 0.45F, 0.55F, 0.64F, 0.74F};
    private static final int RED = 112;
    private static final int GREEN = 88;
    private static final int BLUE = 40;

    private static final Map<String, ResourceLocation> PAINTED = new HashMap<>();

    private DirtyOutfits() {
    }

    /** Forgets everything, because another resource pack may bring other outfits. */
    static void clear() {
        PAINTED.values().stream().filter(McaOutfits::isPainted)
                .forEach(Minecraft.getInstance().getTextureManager()::release);
        PAINTED.clear();
    }

    /** @return the clean outfit if it is clean, or if its picture is no file, as with those downloaded by MCA's library */
    static ResourceLocation get(ResourceLocation outfit, int stage) {
        return stage <= Contamination.CLEAN ? outfit : PAINTED.computeIfAbsent(stage + "/" + outfit, key -> paint(outfit, stage));
    }

    private static ResourceLocation paint(ResourceLocation outfit, int stage) {
        Optional<Resource> file = Minecraft.getInstance().getResourceManager().getResource(outfit);
        if (file.isEmpty()) {
            return outfit;
        }
        try (InputStream in = file.get().open()) {
            NativeImage image = NativeImage.read(in);
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    image.setPixelRGBA(x, y, stain(image.getPixelRGBA(x, y), x, y, stage));
                }
            }
            ResourceLocation id = RealisticLife.id(FOLDER + stage + "/" + outfit.getNamespace() + "/" + outfit.getPath());
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
            return id;
        } catch (IOException e) {
            RealisticLife.LOGGER.warn("Cannot read the outfit {}, it stays clean", outfit, e);
            return outfit;
        }
    }

    /** @param color as in NativeImage: alpha, blue, green, red from the highest byte on */
    static int stain(int color, int x, int y, int stage) {
        float noise = 0.25F * noise(x / 4, y / 4, 1) + 0.35F * noise(x / 2, y / 2, 2) + 0.4F * noise(x, y, 3);
        // The sum of three noises gathers around the middle; this spreads it evenly again.
        float rank = Math.max(0.0F, Math.min(1.0F, (noise - 0.5F) * 1.5F + 0.5F));
        if (color >>> 24 == 0 || rank >= COVER[stage - 1]) {
            return color;
        }
        int red = color & 255;
        int green = color >> 8 & 255;
        int blue = color >> 16 & 255;
        float light = (red + green + blue) / 3.0F;
        float strength = STRENGTH[stage - 1] * Math.max(0.3F, Math.min(1.0F, light / 58.0F));
        float shade = (0.75F + 0.4F * noise(x, y, 4)) * (0.8F + light / 420.0F);
        return color & 0xFF000000 | mix(blue, BLUE * shade, strength) << 16 | mix(green, GREEN * shade, strength) << 8
                | mix(red, RED * shade, strength);
    }

    private static int mix(int cloth, float dirt, float strength) {
        return Math.max(0, Math.min(255, Math.round(cloth * (1.0F - strength) + dirt * strength)));
    }

    /** A fixed value between 0 and 1 for each place. */
    private static float noise(int x, int y, int salt) {
        int h = x * 374761393 + y * 668265263 + salt * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        h = (h ^ h >>> 16) * 668265263;
        return ((h ^ h >>> 15) & 0xFFFF) / 65535.0F;
    }
}
