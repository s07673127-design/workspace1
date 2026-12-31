package com.civilizations.client;

import com.civilizations.Civilizations;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** What the vanilla enderman model lacks for a woman: a figure, flat straight hair, and a skirt or a beanie. All follow the vanilla parts. */
final class EnderWomanModel {
    static final ModelLayerLocation FIGURE = new ModelLayerLocation(Civilizations.id("ender_woman"), "figure");
    static final ModelLayerLocation HAIR = new ModelLayerLocation(Civilizations.id("ender_woman"), "hair");
    /** Ends at the waist, the hips or the knees. */
    static final List<String> LENGTHS = List.of("waist", "hips", "knees");
    private static final int[] LONG = {13, 17, 22};

    private final ModelPart chest;
    private final ModelPart eyes;
    private final ModelPart hair;

    EnderWomanModel(ModelPart figure, ModelPart hair) {
        this.chest = figure.getChild("chest");
        this.eyes = figure.getChild("eyes");
        this.hair = hair;
    }

    /** The front of the chest has the place of the body's front in the texture, so every outfit continues on it. */
    static LayerDefinition figure() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("chest", CubeListBuilder.create().texOffs(33, 18)
                .addBox(-4, 0, 0, 8, 5, 3, new CubeDeformation(-0.02F)), PartPose.offsetAndRotation(0, 1, -2, -0.56F, 0, 0));
        // In front of the bright vanilla eyes; it has the place of the eyes in the texture.
        mesh.getRoot().addOrReplaceChild("eyes", CubeListBuilder.create()
                .texOffs(8, 12).addBox(-4, -4, -4.03F, 3, 1, 0, new CubeDeformation(0.06F, 0.06F, 0))
                .texOffs(13, 12).addBox(1, -4, -4.03F, 3, 1, 0, new CubeDeformation(0.06F, 0.06F, 0)), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    /** Hair in sheets without thickness. The eyes are in the row from -4 to -3 and stay free. */
    static LayerDefinition hair() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(0.25F)), PartPose.ZERO);
        for (int i = 0; i < 4; i++) {
            root.addOrReplaceChild("fringe_" + i, CubeListBuilder.create().texOffs(16 * i, 16)
                    .addBox(-4, -8.2F, -4.4F, 8, 5, 0, new CubeDeformation(0.3F, 0, 0)), PartPose.ZERO);
        }
        for (int i = 0; i < LONG.length; i++) {
            root.addOrReplaceChild(LENGTHS.get(i), CubeListBuilder.create().texOffs(20 * i, 24).addBox(-5, 0, 0, 10, LONG[i], 0), PartPose.offset(0, -3, 4.3F));
        }
        root.addOrReplaceChild("sides", CubeListBuilder.create()
                .texOffs(0, 46).addBox(-4.45F, 0, -0.7F, 0, 13, 5)
                .texOffs(0, 46).addBox(4.45F, 0, -0.7F, 0, 13, 5), PartPose.offset(0, -4, 0));
        root.addOrReplaceChild("locks", CubeListBuilder.create()
                .texOffs(12, 48).addBox(-4.6F, 0, 0, 2, 11, 0, new CubeDeformation(-0.2F, 0, 0))
                .texOffs(16, 48).addBox(2.6F, 0, 0, 2, 11, 0, new CubeDeformation(-0.2F, 0, 0)), PartPose.offset(0, -6, -4.45F));
        root.addOrReplaceChild("beanie", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4, -9, -4, 8, 3, 8, new CubeDeformation(0.6F))
                .texOffs(32, 11).addBox(0.6F, -10.9F, 0.6F, 3, 2, 3, new CubeDeformation(0.2F)), PartPose.ZERO);
        root.addOrReplaceChild("beanie_eyes", CubeListBuilder.create()
                .texOffs(44, 11).addBox(-3.4F, -8.3F, -4.65F, 3, 1, 0)
                .texOffs(50, 11).addBox(0.4F, -8.3F, -4.65F, 3, 1, 0), PartPose.ZERO);
        root.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(32, 48)
                .addBox(-4, 10, -2, 8, 4, 4, new CubeDeformation(0.5F)), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    static int fringeOf(UUID id) {
        return (int) ((id.getMostSignificantBits() >>> 40 ^ id.getLeastSignificantBits() >>> 23) & 3);
    }

    /** Half of them wear the beanie. Like the other two the same for everybody and after every restart, without a value to save. */
    static boolean hasBeanie(UUID id) {
        return ((id.getMostSignificantBits() >>> 21 ^ id.getLeastSignificantBits() >>> 37) & 1) == 0;
    }

    static String lengthOf(UUID id) {
        return LENGTHS.get(Math.floorMod((id.getMostSignificantBits() ^ id.getLeastSignificantBits() >>> 7) * 31 >> 5, LENGTHS.size()));
    }

    void renderFigure(HumanoidModel<?> parent, PoseStack pose, VertexConsumer buffer, int light, int overlay) {
        pose.pushPose();
        parent.body.translateAndRotate(pose);
        chest.render(pose, buffer, light, overlay);
        pose.popPose();
    }

    void renderEyes(HumanoidModel<?> parent, PoseStack pose, VertexConsumer buffer, int overlay) {
        pose.pushPose();
        parent.head.translateAndRotate(pose);
        eyes.render(pose, buffer, LightTexture.FULL_BRIGHT, overlay);
        pose.popPose();
    }

    /** @param fringe null keeps the forehead free for a diadem */
    void renderHair(HumanoidModel<?> parent, String length, @Nullable Integer fringe, boolean beanie, PoseStack pose, VertexConsumer buffer, int light, int overlay) {
        pose.pushPose();
        parent.head.translateAndRotate(pose);
        hair.getChild("cap").render(pose, buffer, light, overlay);
        if (fringe != null) {
            hair.getChild("fringe_" + fringe).render(pose, buffer, light, overlay);
        }
        for (String name : List.of(length, "sides", "locks")) { // hangs down, wherever she looks
            ModelPart part = hair.getChild(name);
            part.xRot = -parent.head.xRot;
            part.render(pose, buffer, light, overlay);
        }
        if (beanie) {
            hair.getChild("beanie").render(pose, buffer, light, overlay);
            hair.getChild("beanie_eyes").render(pose, buffer, LightTexture.FULL_BRIGHT, overlay);
        }
        pose.popPose();
    }

    void renderSkirt(HumanoidModel<?> parent, PoseStack pose, VertexConsumer buffer, int light, int overlay) {
        pose.pushPose();
        parent.body.translateAndRotate(pose);
        hair.getChild("skirt").render(pose, buffer, light, overlay);
        pose.popPose();
    }
}
