package com.realisticlife.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.realisticlife.config.ClientConfig;
import forge.net.conczin.mca.MCAClient;
import forge.net.conczin.mca.client.model.CommonVillagerModel;
import forge.net.conczin.mca.client.render.layer.VillagerLayer;
import forge.net.conczin.mca.entity.VillagerLike;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Wraps MCA's outfit layer of players. MCA would draw the outfit always; here it is the look of the medieval shirt and
 * trousers, drawn by {@link ClothingLayer}. MCA's data stays as the player set it.
 */
final class McaOutfitLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private final VillagerLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> outfit;

    @SuppressWarnings("unchecked")
    McaOutfitLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
                   RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> outfit) {
        super(parent);
        this.outfit = (VillagerLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>) (Object) outfit;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        if (ClientConfig.SHOW_MCA_OUTFIT.get()) {
            outfit.render(pose, buffers, light, player, limbSwing, limbSwingAmount, partialTick, age, headYaw, headPitch);
        }
    }

    /** The outfit the player chose in MCA; null where MCA itself would not draw one, such as with the player's own skin. */
    @Nullable
    ResourceLocation texture(AbstractClientPlayer player) {
        if (!MCAClient.useVillagerRenderer(player.getUUID())) {
            return null;
        }
        VillagerLike<?> villager = CommonVillagerModel.getVillager(player);
        if (villager == null || villager.hasCustomSkin()) {
            return null;
        }
        ResourceLocation texture = McaOutfits.unfiltered(() -> outfit.getSkin(player));
        return texture != null && outfit.canUse(texture) ? texture : null;
    }

    /** Hats, hoods and scarves of the outfit, in the size MCA gives them. */
    void renderHead(PoseStack pose, MultiBufferSource buffers, int light, ResourceLocation texture) {
        HumanoidModel<AbstractClientPlayer> parent = getParentModel();
        PlayerModel<AbstractClientPlayer> model = outfit.model;
        parent.copyPropertiesTo(model);
        model.setAllVisible(false);
        model.head.visible = parent.head.visible;
        model.hat.visible = parent.head.visible;
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light,
                OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
    }
}
