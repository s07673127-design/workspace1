package com.civilizations.client;

import com.civilizations.Civilizations;
import com.civilizations.citizen.Citizen;
import com.civilizations.citizen.Gender;
import com.civilizations.config.ClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Clothes and hair of a citizen, drawn over the unchanged vanilla texture with the unchanged vanilla model. */
final class CitizenLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private static final Map<String, Optional<ResourceLocation>> TEXTURES = new HashMap<>();

    CitizenLayer(RenderLayerParent<T, M> parent) {
        super(parent);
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
        if (citizen.storedGender() != Gender.NONE) {
            draw(pose, buffers, light, entity, folder + citizen.storedGender().id());
        }
        if (!entity.isBaby()) {
            String profession = citizen.profession().id().getPath();
            String gendered = folder + profession + "_" + citizen.storedGender().id();
            draw(pose, buffers, light, entity, texture(gendered) != null ? gendered : folder + profession);
            ResourceLocation glow = texture(folder + profession + "_glow");
            if (glow != null) {
                getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(glow)), LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
            }
        }
        if (citizen.isCaptive()) {
            draw(pose, buffers, light, entity, folder + "ropes");
        }
    }

    private void draw(PoseStack pose, MultiBufferSource buffers, int light, T entity, String name) {
        ResourceLocation texture = texture(name);
        if (texture != null) {
            getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light,
                    LivingEntityRenderer.getOverlayCoords(entity, 0.0F), 1.0F, 1.0F, 1.0F, 1.0F);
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
