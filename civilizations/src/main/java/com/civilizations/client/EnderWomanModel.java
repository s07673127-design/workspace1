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

/** What the vanilla enderman model lacks for a woman: a figure on the body and hair on the head. Both follow the vanilla parts. */
final class EnderWomanModel {
    static final ModelLayerLocation FIGURE = new ModelLayerLocation(Civilizations.id("ender_woman"), "figure");
    static final ModelLayerLocation HAIR = new ModelLayerLocation(Civilizations.id("ender_woman"), "hair");
    static final List<String> STYLES = List.of("high_tail", "long", "ponytail", "twin_tails", "braid", "bob", "twin_buns", "side_braid", "waves", "wild");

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

    static LayerDefinition hair() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // Shared by all styles. The eyes are in the row from -4 to -3 and stay free.
        root.addOrReplaceChild("cap", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.3F, -8.6F, -4.3F, 8.6F, 1, 8.6F)
                .texOffs(4, 20).addBox(-4.3F, -8.5F, 3.4F, 8.6F, 6, 1)
                .texOffs(24, 30).addBox(3.4F, -8.5F, -1.5F, 1, 5, 5.8F)
                .texOffs(24, 30).addBox(-4.4F, -8.5F, -1.5F, 1, 5, 5.8F), PartPose.ZERO);
        for (int side = -1; side <= 1; side += 2) { // combed to one side
            root.addOrReplaceChild(side < 0 ? "fringe_0" : "fringe_1", CubeListBuilder.create()
                    .texOffs(2, 40).addBox(from(side, 1.35F, 3), -8.5F, -4.7F, 3, 3.6F, 1)
                    .texOffs(12, 40).addBox(from(side, -0.65F, 2), -8.5F, -4.6F, 2, 2.6F, 1)
                    .texOffs(20, 40).addBox(from(side, -4.35F, 3.7F), -8.5F, -4.7F, 3.7F, 1.8F, 1)
                    .texOffs(32, 40).addBox(from(side, -4.4F, 1), -8.5F, -4.5F, 1, 4, 3), PartPose.ZERO);
        }
        root.addOrReplaceChild("fringe_2", CubeListBuilder.create() // straight
                .texOffs(2, 40).addBox(-4.4F, -8.5F, -4.7F, 8.8F, 3.4F, 1)
                .texOffs(32, 40).addBox(-4.5F, -8.5F, -4.4F, 1, 6, 3)
                .texOffs(32, 40).addBox(3.5F, -8.5F, -4.4F, 1, 6, 3), PartPose.ZERO);
        CubeListBuilder curtain = CubeListBuilder.create(); // parted in the middle, with long locks beside the face
        for (int side = -1; side <= 1; side += 2) {
            curtain.texOffs(2, 40).addBox(from(side, 0.4F, 2), -8.5F, -4.6F, 2, 1.6F, 1)
                    .texOffs(12, 40).addBox(from(side, 2.4F, 2), -8.5F, -4.7F, 2, 3.4F, 1)
                    .texOffs(40, 0).addBox(from(side, 4, 1), -8.5F, -4.6F, 1, side > 0 ? 11 : 9.6F, 1.4F);
        }
        root.addOrReplaceChild("fringe_3", curtain, PartPose.ZERO);

        CubeListBuilder[] parts = new CubeListBuilder[STYLES.size()];
        for (int i = 0; i < parts.length; i++) {
            parts[i] = CubeListBuilder.create();
        }
        // high tail: tied on top of the head, falling over the back
        parts[0].texOffs(20, 8).addBox(-1.4F, -10.2F, 0.6F, 2.8F, 1.8F, 2.8F)
                .texOffs(0, 0).addBox(-2, -12, 0.8F, 4, 2.2F, 4.6F)
                .texOffs(8, 20).addBox(-2.2F, -11, 4.8F, 4.4F, 9, 2.2F)
                .texOffs(8, 28).addBox(-1.6F, -2, 5, 3.2F, 5, 1.8F)
                .texOffs(8, 24).addBox(-0.8F, 3, 5.2F, 1.6F, 2, 1.4F);
        // long: straight down to the waist
        parts[1].texOffs(4, 20).addBox(-4.3F, -2.5F, 3.4F, 8.6F, 11, 1)
                .texOffs(24, 30).addBox(3.5F, -3.5F, 0.4F, 1, 10, 4)
                .texOffs(24, 30).addBox(-4.5F, -3.5F, 0.4F, 1, 10, 4);
        // ponytail
        parts[2].texOffs(0, 0).addBox(-1.5F, -8.6F, 4.2F, 3, 3, 2.4F)
                .texOffs(8, 20).addBox(-1.9F, -6.6F, 5.4F, 3.8F, 8, 2)
                .texOffs(8, 28).addBox(-1.3F, 1.4F, 5.6F, 2.6F, 4, 1.6F);
        // twin tails
        for (int side = -1; side <= 1; side += 2) {
            float x = side > 0 ? 4.2F : -6.2F;
            parts[3].texOffs(0, 0).addBox(x, -7.6F, 0, 2, 2, 2)
                    .texOffs(8, 20).addBox(x + side * 0.6F - 0.2F, -6, -0.3F, 2.4F, 9, 2.6F)
                    .texOffs(8, 28).addBox(x + side * 0.6F + 0.3F, 3, 0.2F, 1.4F, 3, 1.6F);
        }
        // braid down the back
        for (int i = 0; i < 6; i++) {
            float w = i == 5 ? 1.4F : i % 2 == 0 ? 3 : 2.2F;
            parts[4].texOffs(4 + 6 * (i % 3), 22).addBox(-w / 2, -4 + 2.4F * i, 3.8F, w, 2.4F, i % 2 == 0 ? 1.8F : 1.4F);
        }
        // bob: chin length, wider at the bottom
        parts[5].texOffs(4, 20).addBox(-4.7F, -3, 3.3F, 9.4F, 3, 1.4F)
                .texOffs(24, 30).addBox(3.4F, -4, -2.6F, 1.3F, 4, 6.4F)
                .texOffs(24, 30).addBox(-4.7F, -4, -2.6F, 1.3F, 4, 6.4F);
        // twin buns
        for (int side = -1; side <= 1; side += 2) {
            parts[6].texOffs(0, 0).addBox(side * 3.6F - 1.8F, -11.6F, -1, 3.6F, 3.6F, 3.6F)
                    .texOffs(20, 8).addBox(side * 3.6F - 1, -12.2F, -0.2F, 2, 0.8F, 2);
        }
        // braid over one shoulder
        for (int i = 0; i < 5; i++) {
            float w = i == 4 ? 1.2F : i % 2 == 0 ? 2.4F : 1.8F;
            parts[7].texOffs(4 + 6 * (i % 3), 22).addBox(4.3F - w / 2, -3.6F + 2.2F * i, -4.6F, w, 2.2F, i % 2 == 0 ? 2 : 1.6F);
        }
        parts[7].texOffs(24, 30).addBox(3.5F, -4.4F, -3, 1.1F, 2, 5);
        // waves: long with steps to both sides
        for (int i = 0; i < 5; i++) {
            float shift = i % 2 == 0 ? 0.5F : -0.5F;
            parts[8].texOffs(2 + 3 * i, 20).addBox(-4.4F + shift, -2.6F + 2.2F * i, 3.3F, 8.8F, 2.2F, i % 2 == 0 ? 1.7F : 1.2F)
                    .texOffs(24, 30).addBox(3.5F + shift * 0.6F, -3.6F + 2.2F * i, -0.4F, 1.2F, 2.2F, 4)
                    .texOffs(24, 30).addBox(-4.7F + shift * 0.6F, -3.6F + 2.2F * i, -0.4F, 1.2F, 2.2F, 4);
        }
        // wild: short, standing in all directions
        float[][] tufts = {{-4.8F, -10, -2.6F}, {-2.4F, -10.4F, -0.6F}, {0.8F, -10.6F, -2.8F}, {2.8F, -9.8F, 0.4F}, {-1, -10.2F, 2},
                {-4.9F, -7.6F, 2.6F}, {3, -7.2F, 2.8F}, {-1.4F, -6.4F, 3.6F}, {-3.8F, -3.6F, 3.4F}, {1.6F, -3.2F, 3.4F}, {4, -5, 0.6F}, {-5.4F, -5.2F, 0.2F}};
        for (int i = 0; i < tufts.length; i++) {
            parts[9].texOffs(3 * i, 10).addBox(tufts[i][0], tufts[i][1], tufts[i][2], i % 3 == 0 ? 2.4F : 1.8F, 2.6F, 2);
        }
        for (int i = 0; i < parts.length; i++) {
            root.addOrReplaceChild(STYLES.get(i), parts[i], PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** The left edge of a box that starts at a distance from the middle, on either side. */
    private static float from(int side, float distance, float width) {
        return side > 0 ? distance : -distance - width;
    }

    static int fringeOf(UUID id) {
        return (int) ((id.getMostSignificantBits() >>> 40 ^ id.getLeastSignificantBits() >>> 23) & 3);
    }

    /** The same for everybody and after every restart, without a value to save. */
    static String styleOf(UUID id) {
        return STYLES.get(Math.floorMod((id.getMostSignificantBits() ^ id.getLeastSignificantBits() >>> 7) * 31 >> 5, STYLES.size()));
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
    void renderHair(HumanoidModel<?> parent, String style, @Nullable Integer fringe, PoseStack pose, VertexConsumer buffer, int light, int overlay) {
        pose.pushPose();
        parent.head.translateAndRotate(pose);
        hair.getChild("cap").render(pose, buffer, light, overlay);
        if (fringe != null) {
            hair.getChild("fringe_" + fringe).render(pose, buffer, light, overlay);
        }
        hair.getChild(style).render(pose, buffer, light, overlay);
        pose.popPose();
    }
}
