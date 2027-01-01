package com.wildcrowntweaks.mixin;

import com.wildcrowntweaks.client.HandsConfig;
import com.wildcrowntweaks.client.Relief;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Flat items get straight edges in the hand, on mobs and in frames. Things on the ground keep the simple one: there can be hundreds of them. */
@Mixin(ItemRenderer.class)
abstract class ItemShapeMixin {
    @ModifyVariable(method = {"render", "m_115143_"}, at = @At("HEAD"), argsOnly = true, remap = false)
    private BakedModel wildcrowntweaks$shape(BakedModel model, ItemStack stack, ItemDisplayContext context) {
        if (context == ItemDisplayContext.GUI || context == ItemDisplayContext.GROUND || stack.isEmpty() || !HandsConfig.SPEC.isLoaded() || !HandsConfig.SHAPE.get()) {
            return model;
        }
        return Relief.of(model);
    }
}
