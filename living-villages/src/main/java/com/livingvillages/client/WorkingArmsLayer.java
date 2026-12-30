package com.livingvillages.client;

import com.livingvillages.LivingVillages;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Unfolds the arms of a vanilla villager at work, in the colours of their own clothes. */
final class WorkingArmsLayer extends RenderLayer<Villager, VillagerModel<Villager>> {
    static final ModelLayerLocation LOCATION = new ModelLayerLocation(LivingVillages.id("working_arms"), "main");

    private final ModelPart right;
    private final ModelPart left;
    private final ItemInHandRenderer items;

    WorkingArmsLayer(RenderLayerParent<Villager, VillagerModel<Villager>> parent, ModelPart root, ItemInHandRenderer items) {
        super(parent);
        right = root.getChild("right");
        left = root.getChild("left");
        this.items = items;
    }

    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        for (boolean isLeft : new boolean[] {false, true}) {
            float x = isLeft ? -1.0F : -3.0F;
            var arm = mesh.getRoot().addOrReplaceChild(isLeft ? "left" : "right", CubeListBuilder.create(),
                    PartPose.offset(isLeft ? 5.0F : -5.0F, 2.0F, 0.0F));
            arm.addOrReplaceChild("sleeve", CubeListBuilder.create().texOffs(44, 22).mirror(isLeft).addBox(x, -2.0F, -2.0F, 4.0F, 8.0F, 4.0F),
                    PartPose.ZERO);
            arm.addOrReplaceChild("hand", CubeListBuilder.create().texOffs(44, 22).mirror(isLeft).addBox(x, 6.0F, -2.0F, 4.0F, 4.0F, 4.0F),
                    PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void render(PoseStack stack, MultiBufferSource buffers, int light, Villager villager, float walk, float walkAmount, float partial,
            float age, float headYaw, float headPitch) {
        WorkPoses.State state = WorkPoses.get(villager);
        if (state == null || villager.isInvisible() || villager.isBaby()) {
            return;
        }
        pose(state, walk, walkAmount, partial, age);
        int overlay = LivingEntityRenderer.getOverlayCoords(villager, 0.0F);
        ResourceLocation type = BuiltInRegistries.VILLAGER_TYPE.getKey(villager.getVillagerData().getType());
        VillagerProfession job = villager.getVillagerData().getProfession();
        ResourceLocation profession = BuiltInRegistries.VILLAGER_PROFESSION.getKey(job);
        draw(stack, buffers, getTextureLocation(villager), light, overlay, true);
        draw(stack, buffers, clothes("type", type), light, overlay, false);
        if (job != VillagerProfession.NONE) {
            draw(stack, buffers, clothes("profession", profession), light, overlay, false);
        }

        ItemStack held = villager.getMainHandItem();
        if (!held.isEmpty()) {
            stack.pushPose();
            right.translateAndRotate(stack);
            stack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            stack.mulPose(Axis.YP.rotationDegrees(180.0F));
            stack.translate(1.0F / 16.0F, 0.125F, -0.625F);
            items.renderItem(villager, held, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, stack, buffers, light);
            stack.popPose();
        }
    }

    private void draw(PoseStack stack, MultiBufferSource buffers, ResourceLocation texture, int light, int overlay, boolean hands) {
        right.getChild("hand").visible = hands;
        left.getChild("hand").visible = hands;
        var buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        right.render(stack, buffer, light, overlay);
        left.render(stack, buffer, light, overlay);
    }

    private static ResourceLocation clothes(String folder, ResourceLocation id) {
        return id.withPath(p -> "textures/entity/villager/" + folder + "/" + p + ".png");
    }

    private void pose(WorkPoses.State state, float walk, float walkAmount, float partial, float age) {
        float breath = Mth.cos(age * 0.09F) * 0.04F;
        right.setRotation(0.0F, 0.0F, 0.05F + breath);
        left.setRotation(Mth.cos(walk * 0.6662F) * 1.2F * walkAmount * 0.5F, 0.0F, -0.05F - breath);
        switch (state.pose) {
            case WORK -> {
                float swing = state.swingProgress(partial);
                float strike = Mth.sin(swing * Mth.PI);
                right.xRot = -0.75F - strike * 1.25F;
                right.yRot = -strike * 0.35F;
                left.xRot = -0.45F;
                left.yRot = 0.25F;
            }
            case FISH -> {
                right.xRot = -0.95F + breath - Mth.sin(state.swingProgress(partial) * Mth.PI) * 0.9F;
                left.xRot = -0.8F + breath;
                left.yRot = 0.5F;
            }
            case TORCH -> right.xRot = -1.35F + breath + Mth.cos(walk * 0.6662F) * 0.12F * walkAmount;
            case HEAL -> {
                float circle = age * 0.25F;
                right.xRot = -1.35F + Mth.sin(circle) * 0.12F;
                right.yRot = -0.15F + Mth.cos(circle) * 0.12F;
                left.xRot = -1.2F - Mth.sin(circle) * 0.12F;
                left.yRot = 0.3F;
            }
            default -> {
            }
        }
    }
}
