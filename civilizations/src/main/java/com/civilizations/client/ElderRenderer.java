package com.civilizations.client;

import com.civilizations.ender.EndermanElder;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EndermanRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.monster.EnderMan;

final class ElderRenderer extends EndermanRenderer {
    ElderRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius *= EndermanElder.SCALE;
        addLayer(new CitizenLayer<>(this, new EnderWomanModel(context.bakeLayer(EnderWomanModel.FIGURE), context.bakeLayer(EnderWomanModel.HAIR))));
    }

    @Override
    protected void scale(EnderMan elder, PoseStack pose, float partialTick) {
        pose.scale(EndermanElder.SCALE, EndermanElder.SCALE, EndermanElder.SCALE);
    }
}
