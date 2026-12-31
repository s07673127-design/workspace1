package com.civilizations.client;

import com.civilizations.Civilizations;
import com.civilizations.citizen.Citizen;
import com.civilizations.citizen.Gender;
import com.civilizations.config.ClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Clothes and hair of a citizen, drawn over the unchanged vanilla texture and model. Women of the Endermen get a skin of their own, a figure and flat straight hair. */
final class CitizenLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private static final Map<String, Optional<ResourceLocation>> TEXTURES = new HashMap<>();

    @Nullable
    private final EnderWomanModel woman;

    CitizenLayer(RenderLayerParent<T, M> parent, @Nullable EnderWomanModel woman) {
        super(parent);
        this.woman = woman;
    }

    static void clearCache() {
        TEXTURES.clear();
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount,
                       float partialTick, float age, float headYaw, float headPitch) {
        Citizen citizen = Citizen.get(entity);
        if (citizen == null || citizen.profession() == null || entity.isInvisible() || !ClientConfig.CITIZEN_LOOKS.get()) {
            return;
        }
        String folder = citizen.civilization().id().getPath() + "/";
        boolean female = woman != null && citizen.storedGender() == Gender.FEMALE && getParentModel() instanceof HumanoidModel<?>;
        if (female) {
            woman.renderFigure((HumanoidModel<?>) getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(entity))),
                    light, LivingEntityRenderer.getOverlayCoords(entity, 0.0F));
        }
        boolean elder = citizen.profession().id().getPath().equals("ender_elder");
        boolean beanie = female && !elder && EnderWomanModel.hasBeanie(entity.getUUID());
        String skin = folder + citizen.storedGender().id() + (beanie ? "_hat" : "");
        if (citizen.storedGender() != Gender.NONE) {
            draw(pose, buffers, light, entity, skin, female);
        }
        // Women of the Endermen wear no clothes of their profession over their own skin and top, only an Elder has her robe.
        if (!entity.isBaby() && (!female || elder)) {
            String profession = citizen.profession().id().getPath();
            String gendered = folder + profession + "_" + citizen.storedGender().id();
            draw(pose, buffers, light, entity, texture(gendered) != null ? gendered : folder + profession, female);
            ResourceLocation glow = texture(folder + profession + "_glow");
            if (glow != null) {
                getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(glow)), LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
            }
        }
        if (female) {
            HumanoidModel<?> parent = (HumanoidModel<?>) getParentModel();
            int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
            ResourceLocation face = texture(skin);
            if (face != null) {
                woman.renderEyes(parent, pose, buffers.getBuffer(RenderType.entityCutout(face)), overlay);
            }
            ResourceLocation hair = texture(folder + "hair");
            if (hair != null) {
                // Culled, because a sheet without thickness has its front and its back at the same place.
                woman.renderHair(parent, EnderWomanModel.lengthOf(entity.getUUID()), elder ? null : beanie ? 0 : EnderWomanModel.fringeOf(entity.getUUID()), beanie,
                        pose, buffers.getBuffer(RenderType.entityCutout(hair)), light, overlay);
                if (!elder && !beanie) {
                    woman.renderSkirt(parent, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(hair)), light, overlay);
                }
            }
        }
        if (citizen.isCaptive()) {
            draw(pose, buffers, light, entity, folder + "ropes", female);
        }
    }

    private void draw(PoseStack pose, MultiBufferSource buffers, int light, T entity, String name, boolean figure) {
        ResourceLocation texture = texture(name);
        if (texture != null) {
            int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
            VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
            getParentModel().renderToBuffer(pose, buffer, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
            if (figure) {
                woman.renderFigure((HumanoidModel<?>) getParentModel(), pose, buffer, light, overlay);
            }
        }
    }

    /** Null if there is no such texture, for example for professions of other mods. */
    private static ResourceLocation texture(String name) {
        return TEXTURES.computeIfAbsent(name, key -> {
            ResourceLocation id = Civilizations.id("textures/entity/" + key + ".png");
            return Minecraft.getInstance().getResourceManager().getResource(id).map(resource -> id);
        }).orElse(null);
    }
}
