package com.mcatogether.client;

import com.mcatogether.Table;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** The food lies on the plates. */
final class PlatesView implements BlockEntityRenderer<Table.Plates> {
    private final ItemRenderer items;

    PlatesView(BlockEntityRendererProvider.Context context) {
        items = context.getItemRenderer();
    }

    @Override
    public void render(Table.Plates plates, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            ItemStack food = plates.on(side);
            if (food.isEmpty() || !plates.getBlockState().getValue(Table.plate(side))) {
                continue;
            }
            pose.pushPose();
            pose.translate(0.5 + side.getStepX() * 0.28, 0.095, 0.5 + side.getStepZ() * 0.28);
            pose.mulPose(Axis.YP.rotationDegrees(180 - side.toYRot()));
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(0.36F, 0.36F, 0.36F);
            items.renderStatic(food, ItemDisplayContext.FIXED, light, overlay, pose, buffers, plates.getLevel(), 0);
            pose.popPose();
        }
    }
}
