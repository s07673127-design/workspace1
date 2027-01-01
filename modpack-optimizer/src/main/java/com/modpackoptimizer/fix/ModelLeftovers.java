package com.modpackoptimizer.fix;

import com.modpackoptimizer.ModpackOptimizer;
import java.util.HashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.ModelBakery;

/**
 * Forge keeps everything the block models were made from. The text of all blockstate files, about 45 MB in a large pack, is
 * only read while the models are made, and is read from the disk again on the next reload.
 */
public final class ModelLeftovers {
    /** One task later, so that every mod that waits for the models has had them. */
    public static void later(ModelBakery bakery) {
        Minecraft.getInstance().tell(() -> {
            bakery.blockStateResources = new HashMap<>();
            try {
                bakery.topLevelModels.clear();
            } catch (UnsupportedOperationException e) {
                // another mod keeps its own kind of map there
            }
            ModpackOptimizer.LOG.info("Texts of the block models dropped from memory");
        });
    }

    private ModelLeftovers() {}
}
