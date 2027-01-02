package com.realisticlife.client;

import com.realisticlife.RealisticLife;
import com.realisticlife.clothing.ClothingItem;
import com.realisticlife.clothing.ClothingType;
import com.realisticlife.clothing.Contamination;
import com.realisticlife.config.ClientConfig;
import com.realisticlife.life.PlayerLife;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/** Decides what MCA gets to see of a player's outfit. */
public final class McaOutfits {
    private static boolean asking;

    private McaOutfits() {
    }

    /** Runs a question of this mod for the outfit itself, whatever the player wears. */
    static <T> T unfiltered(Supplier<T> question) {
        asking = true;
        try {
            return question.get();
        } finally {
            asking = false;
        }
    }

    /** The outfit as it is without this mod, dirty like the shirt, or null while no shirt is worn. */
    @Nullable
    public static ResourceLocation visible(AbstractClientPlayer player, ResourceLocation outfit) {
        PlayerLife life = PlayerLife.get(player);
        if (asking || life == null || ClientConfig.SHOW_MCA_OUTFIT.get()) {
            return outfit;
        }
        ItemStack shirt = life.visibleClothing(ClothingType.SHIRT);
        if (!ClientConfig.OUTFIT_WITH_CLOTHES.get() || !(shirt.getItem() instanceof ClothingItem)) {
            return null;
        }
        return DirtyOutfits.get(outfit, Contamination.stage(shirt));
    }

    public static boolean isPainted(@Nullable ResourceLocation texture) {
        return texture != null && texture.getNamespace().equals(RealisticLife.MOD_ID)
                && texture.getPath().startsWith(DirtyOutfits.FOLDER);
    }
}
