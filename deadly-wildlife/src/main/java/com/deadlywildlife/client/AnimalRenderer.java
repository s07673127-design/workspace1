package com.deadlywildlife.client;

import com.deadlywildlife.DeadlyWildlife;
import com.deadlywildlife.Species;
import com.deadlywildlife.entity.DeadlyAnimal;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class AnimalRenderer extends MobRenderer<DeadlyAnimal, AnimalModel> {
    private final Species species;
    private final ResourceLocation texture;

    public AnimalRenderer(EntityRendererProvider.Context context, Species species) {
        super(context, new AnimalModel(context.bakeLayer(layer(species)), species), species.swims() ? 0 : Math.min(1.1F, species.width * .5F));
        this.species = species;
        texture = DeadlyWildlife.id("textures/entity/" + species.id + ".png");
    }

    public static ModelLayerLocation layer(Species species) {
        return new ModelLayerLocation(DeadlyWildlife.id(species.id), "main");
    }

    @Override
    public ResourceLocation getTextureLocation(DeadlyAnimal animal) {
        return texture;
    }

    @Override
    protected void scale(DeadlyAnimal animal, PoseStack stack, float partialTick) {
        stack.scale(species.scale, species.scale, species.scale);
    }

    @Override
    protected void setupRotations(DeadlyAnimal animal, PoseStack stack, float age, float yaw, float partialTick) {
        super.setupRotations(animal, stack, age, yaw, partialTick);
        if (animal.isInWater() && species.swims() && !species.has("surface") && !species.has("benthic")) {
            // Swimmers point where they swim.
            stack.translate(0, species.height / 2, 0);
            stack.mulPose(Axis.XP.rotationDegrees(-Mth.clamp(Mth.lerp(partialTick, animal.xRotO, animal.getXRot()), -60, 60)));
            stack.translate(0, -species.height / 2, 0);
        }
        float hidden = animal.pose(DeadlyAnimal.HIDDEN, partialTick);
        if (hidden > 0 && species.has("buries")) {
            // Half under the sand.
            stack.translate(0, -hidden * species.height * .5F, 0);
        }
    }

    @Override
    protected float getFlipDegrees(DeadlyAnimal animal) {
        return species.shape.equals("arachnid") || species.shape.equals("insect") || species.shape.equals("snake") ? 180 : 90;
    }
}
