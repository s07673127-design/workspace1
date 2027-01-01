package com.bandits.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Bodies for mobs whose own models are bones. The joints keep their names and places, so the animations of those mods still fit. */
public final class Meshes {
    private static final CubeDeformation OVER = new CubeDeformation(0.3F);

    private Meshes() {}

    private static CubeListBuilder box(int u, int v) {
        return CubeListBuilder.create().texOffs(u, v);
    }

    /** A grown-up human with coat and hat, for the skeletons of Hundred Years War and the jungle skeleton of BetterNether. */
    public static LayerDefinition human() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", box(16, 16).addBox(-4, 0, -2, 8, 12, 4).texOffs(16, 32).addBox(-4, 0, -2, 8, 12, 4, OVER), PartPose.ZERO);
        limbs(root, 0.0F, 2.0F, 12.0F, 0.0F);
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void limbs(PartDefinition root, float x, float shoulder, float hip, float reach) {
        root.addOrReplaceChild("right_arm", box(40, 16).addBox(-3, -2, -2, 4, 12, 4).texOffs(40, 32).addBox(-3, -2, -2, 4, 12, 4, OVER),
                PartPose.offsetAndRotation(x - 5, shoulder, 0, reach, 0, 0));
        root.addOrReplaceChild("left_arm", box(32, 48).addBox(-1, -2, -2, 4, 12, 4).texOffs(48, 48).addBox(-1, -2, -2, 4, 12, 4, OVER),
                PartPose.offsetAndRotation(x + 5, shoulder, 0, reach, 0, 0));
        root.addOrReplaceChild("right_leg", box(0, 16).addBox(-2, 0, -2, 4, 12, 4).texOffs(0, 32).addBox(-2, 0, -2, 4, 12, 4, OVER), PartPose.offset(x - 1.9F, hip, 0));
        root.addOrReplaceChild("left_leg", box(16, 48).addBox(-2, 0, -2, 4, 12, 4).texOffs(0, 48).addBox(-2, 0, -2, 4, 12, 4, OVER), PartPose.offset(x + 1.9F, hip, 0));
    }

    /** The Preserved of Galosphere as a cannibal. */
    public static LayerDefinition cannibal() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0, 24, 0));
        limbs(root, 0.0F, -22.0F, -12.0F, -1.5708F);
        PartDefinition body = root.addOrReplaceChild("body", box(16, 16).addBox(-4, 0, -2, 8, 12, 4).texOffs(16, 32).addBox(-4, 0, -2, 8, 12, 4, OVER), PartPose.offset(0, -24, 0));
        body.addOrReplaceChild("head", box(0, 0).addBox(-4, -8, -4, 8, 8, 8).texOffs(32, 0).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(0.5F)),
                PartPose.offsetAndRotation(0, 0, -0.5F, 0.12F, 0, 0.06F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** The Berserker of Galosphere as the chief of the cannibals: a hunched giant with trophies on his back. */
    public static LayerDefinition brute() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0, 24, 0));
        for (int side : new int[] {-1, 1}) {
            root.addOrReplaceChild(side < 0 ? "rightLeg" : "leftLeg", box(32, 36).addBox(-4, -2.5F, -2, 8, 15, 6), PartPose.offset(7 * side, -12.5F, 11));
            root.addOrReplaceChild(side < 0 ? "rightArm" : "leftArm", box(0, 36).addBox(-4, -3.5F, -4, 8, 24, 8).texOffs(60, 36).addBox(-5, -5, -5, 10, 7, 10),
                    PartPose.offset(10 * side, -20.5F, -8));
        }
        PartDefinition body = root.addOrReplaceChild("body", box(0, 0).addBox(-10, -5.75F, -18.5F, 20, 14, 22), PartPose.offsetAndRotation(0, -17.25F, 9.5F, -0.3927F, 0, 0));
        body.addOrReplaceChild("firstSpike", box(0, 68).addBox(-1, -17, -1, 2, 18, 2).texOffs(8, 68).addBox(-3, -22, -3, 6, 6, 6),
                PartPose.offsetAndRotation(-4, -5.75F, -12, -0.1745F, 0, -0.2F));
        body.addOrReplaceChild("secondSpike", box(0, 68).addBox(-1, -12, -1, 2, 18, 2).texOffs(8, 68).addBox(-3, -17, -3, 6, 6, 6),
                PartPose.offsetAndRotation(5, -5.75F, -6, -0.2618F, 0.3F, 0.25F));
        body.addOrReplaceChild("thirdSpike", box(80, 68).addBox(-1, -11, -1, 2, 12, 2).texOffs(80, 68).addBox(-6, -9, 0, 2, 12, 2),
                PartPose.offsetAndRotation(0, -5.75F, 0.5F, -0.3491F, 0, 0));
        root.addOrReplaceChild("loincloth", box(52, 68).addBox(-6, 0, 0, 12, 9, 1), PartPose.offset(0, -14, 8.2F));
        root.addOrReplaceChild("head", box(84, 0).addBox(-4, -5, -6, 8, 8, 8).texOffs(84, 16).addBox(-4, 3, -6, 8, 2, 5).texOffs(32, 68).addBox(-4, -5, 2.1F, 8, 10, 2),
                PartPose.offset(0, -25, -9));
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** The skeleton dwarfs of Dwarf's Tyranny as dwarfs of flesh and beard. */
    public static LayerDefinition dwarf(String kind) {
        boolean king = kind.equals("king");
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition dwarf = mesh.getRoot().addOrReplaceChild("Dwarf", CubeListBuilder.create(), PartPose.offset(0, 24, -0.5F));
        CubeListBuilder chest = king
                ? box(0, 80).addBox(-6.5F, -16.2F, -3.5F, 14, 16, 8).texOffs(44, 80).addBox(-6.5F, -16.2F, -3.5F, 14, 16, 8, OVER).texOffs(72, 68).addBox(-5.5F, -16, 4.9F, 12, 16, 1)
                : box(0, 0).addBox(-4.5F, -12.2F, -3.5F, 10, 12, 8).texOffs(36, 0).addBox(-4.5F, -12.2F, -3.5F, 10, 12, 8, OVER);
        if (kind.equals("jeweler")) {
            chest.texOffs(0, 56).addBox(-4.5F, -11, 4.8F, 10, 9, 6);
        }
        PartDefinition torso = dwarf.addOrReplaceChild("Torso", chest, PartPose.offset(-0.5F, -8.8F, 0));
        CubeListBuilder skull = box(0, 20).addBox(-4, -7, -4, 8, 7, 8).texOffs(32, 20).addBox(-4, -7, -4, 8, 7, 8, new CubeDeformation(0.45F)).texOffs(84, 20).addBox(-1, -3.7F, -5.4F, 2, 2, 2);
        if (kind.equals("guard")) {
            skull.texOffs(76, 36).addBox(-6.2F, -10, -1, 2, 4, 2).texOffs(76, 36).addBox(4.2F, -10, -1, 2, 4, 2);
        }
        if (king) {
            skull.texOffs(72, 56).addBox(-4, -9.4F, -4, 8, 3, 8, new CubeDeformation(0.25F));
        }
        PartDefinition head = torso.addOrReplaceChild("Head", skull, PartPose.offset(0.5F, -10, king ? -2.5F : -0.5F));
        head.addOrReplaceChild("bandit_beard", box(64, 20).addBox(-4, 0, -2, 8, 7, 2), PartPose.offsetAndRotation(0, -2.2F, -3.8F, -0.08F, 0, 0));
        // joints that the models of the mod ask for; the brows and the helmet are painted or part of the head here
        head.addOrReplaceChild("RightEyebrow", CubeListBuilder.create(), PartPose.offset(0, -5, -4.1F));
        head.addOrReplaceChild("LeftEyebrow", CubeListBuilder.create(), PartPose.offset(0, -5, -4.1F));
        for (String joint : new String[] {"Casque", "bone3", "Pipe", "Beret"}) {
            head.addOrReplaceChild(joint, CubeListBuilder.create(), PartPose.ZERO);
        }
        if (kind.equals("innkeeper")) {
            PartDefinition arms = torso.addOrReplaceChild("Arms", CubeListBuilder.create(), PartPose.offset(0.5F, -10, 0));
            arms.addOrReplaceChild("LeftArm", CubeListBuilder.create(), PartPose.offset(5, 0, 0))
                    .addOrReplaceChild("BrasGauche_r1", arm(true), PartPose.offsetAndRotation(0, 1, 0, -1.1345F, 0, 0));
            arms.addOrReplaceChild("RightArm", CubeListBuilder.create(), PartPose.offset(-5, 0, 0))
                    .addOrReplaceChild("BrasDroit_r1", arm(false), PartPose.offsetAndRotation(0, 1, 0, -1.1345F, 0, 0));
            arms.addOrReplaceChild("Barrel", CubeListBuilder.create(), PartPose.offset(0, 6.4355F, -10.0226F))
                    .addOrReplaceChild("Barrel_r1", box(32, 56).addBox(-10, 0, -4.5F, 10, 11, 10), PartPose.offsetAndRotation(5, -5.4355F, -0.9774F, 0.0873F, 0, 0));
        } else {
            torso.addOrReplaceChild("left_arm", arm(true), king ? PartPose.offset(7.5F, -13, 0) : PartPose.offset(5.5F, -10, 0));
            PartDefinition right = torso.addOrReplaceChild("right_arm", arm(false), king ? PartPose.offset(-6.5F, -13, 0) : PartPose.offset(-4.5F, -10, 0));
            if (kind.equals("blacksmith")) {
                PartDefinition hammer = right.addOrReplaceChild("Marteau", CubeListBuilder.create(), PartPose.offset(-2, 8, 0));
                hammer.addOrReplaceChild("bandit_hammer", box(104, 0).addBox(-0.5F, -10, -0.5F, 1, 14, 1).texOffs(72, 0).addBox(-3, -12, -5, 6, 6, 10),
                        PartPose.rotation(1.5708F, 0, 0));
            }
        }
        for (int side : new int[] {-1, 1}) {
            dwarf.addOrReplaceChild(side < 0 ? "RightLeg" : "LeftLeg", box(36, 36).addBox(-2.5F, 0, -2.5F, 5, 9, 5).texOffs(56, 36).addBox(-2.5F, 4, -2.5F, 5, 5, 5, new CubeDeformation(0.35F)),
                    PartPose.offset(2.5F * side, -9, 0));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static CubeListBuilder arm(boolean left) {
        float x = left ? 0 : -4;
        return CubeListBuilder.create().mirror(left).texOffs(0, 36).addBox(x, -2, -2.5F, 4, 12, 5).texOffs(18, 36).addBox(x, -2, -2.5F, 4, 12, 5, OVER);
    }
}
