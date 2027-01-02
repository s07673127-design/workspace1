package com.modpackoptimizer.fix;

import com.modpackoptimizer.ModpackOptimizer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.ModelBakery;

/**
 * Forge keeps everything the block models were made from. The text of all blockstate files, about 45 MB in a large pack,
 * and the plans of all models, about 100 MB, are only used while the models are made, and are read from the disk again on
 * the next reload.
 */
public final class ModelLeftovers {
    /** One task later, so that every mod that waits for the models has had them. */
    public static void later(ModelBakery bakery) {
        Minecraft.getInstance().tell(() -> {
            bakery.blockStateResources = new HashMap<>();
            bakery.modelResources = new HashMap<>();
            for (Map<?, ?> plan : List.of(bakery.topLevelModels, bakery.unbakedCache, bakery.bakedCache)) {
                try {
                    plan.clear();
                } catch (UnsupportedOperationException e) {
                    // another mod keeps its own kind of map there
                }
            }
            ModpackOptimizer.LOG.info("Texts and plans of the models dropped from memory");
        });
    }

    private ModelLeftovers() {}
}
