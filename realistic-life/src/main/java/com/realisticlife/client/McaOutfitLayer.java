package com.realisticlife.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.realisticlife.config.ClientConfig;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** Wraps MCA's outfit layer of players: the outfit gives way to real clothing, MCA's data stays as the player set it. */
final class McaOutfitLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private final RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> outfit;

    McaOutfitLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
                   RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> outfit) {
        super(parent);
        this.outfit = outfit;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        if (ClientConfig.SHOW_MCA_OUTFIT.get()) {
            outfit.render(pose, buffers, light, player, limbSwing, limbSwingAmount, partialTick, age, headYaw, headPitch);
        }
    }
}
