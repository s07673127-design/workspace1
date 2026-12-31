package com.enderguardian.client.model;

import com.enderguardian.EnderGuardian;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/** Moves the parts of {@link DragonMesh}. Every pose is a sum of weighted poses, so nothing ever snaps. */
public final class DragonModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(EnderGuardian.id("dragon"), "main");
    private static final int NECK = 6;
    private static final int TAIL = 10;
    /** Raised neck in the shape of an S while she stands. */
    private static final float[] PROUD = {-0.78F, -0.42F, -0.10F, 0.28F, 0.48F, 0.40F};
    /** Neck of the sleeping dragon: down to the ground, then around to her side. */
    /** To the side of whoever lies between her front limbs, with the head on the ground. */
    private static final float[] CUDDLING = {0.42F, 0.24F, -0.10F, -0.22F, -0.20F, -0.10F};
    private static final float[] ASLEEP = {0.52F, 0.22F, -0.14F, -0.24F, -0.22F, -0.10F};
    private static final float SLEEP_DROP = 1.2F;
    /** Ticks of a beat of the song she dances to. */
    private static final float BEAT = 10.0F;
    private static final float BODY_HEIGHT = 1.9F;
    /** Height of the chest above the ground, in blocks before scaling. */
    public static final float CHEST_HEIGHT = 2.0F;

    /** The parts that exist once on each side; side is 1 on the right and -1 on the left. */
    private record Side(int side, ModelPart arm, ModelPart forearm, ModelPart hand, ModelPart thigh, ModelPart shin, ModelPart foot, ModelPart wing,
                        ModelPart wingMid, ModelPart wingTip, ModelPart lid, ModelPart ear, ModelPart cheek) {
        static Side of(String name, int side, ModelPart chest, ModelPart hips, ModelPart head) {
            ModelPart arm = chest.getChild(name + "_arm");
            ModelPart forearm = arm.getChild(name + "_forearm");
            ModelPart thigh = hips.getChild(name + "_thigh");
            ModelPart shin = thigh.getChild(name + "_shin");
            ModelPart wing = chest.getChild(name + "_wing");
            ModelPart mid = wing.getChild(name + "_wing_mid");
            return new Side(side, arm, forearm, forearm.getChild(name + "_hand"), thigh, shin, shin.getChild(name + "_foot"), wing, mid,
                    mid.getChild(name + "_wing_tip"), head.getChild(name + "_lid"), head.getChild(name + "_ear"), head.getChild(name + "_cheek"));
        }
    }

    private final ModelPart root;
    private final ModelPart chest;
    private final ModelPart hips;
    private final ModelPart[] neck = new ModelPart[NECK];
    private final ModelPart[] tail = new ModelPart[TAIL];
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart tongue;
    private final List<Side> sides;
    private final List<ModelPart> parts;
    private float bodyPitch;
    private float bodyRoll;
    private float bodyRise;

    public DragonModel(ModelPart baked) {
        root = baked.getChild("root");
        chest = root.getChild("chest");
        hips = chest.getChild("hips");
        for (int i = 0; i < NECK; i++) {
            neck[i] = (i == 0 ? chest : neck[i - 1]).getChild("neck" + (i + 1));
        }
        head = neck[NECK - 1].getChild("head");
        jaw = head.getChild("jaw");
        tongue = jaw.getChild("tongue");
        for (int i = 0; i < TAIL; i++) {
            tail[i] = (i == 0 ? hips : tail[i - 1]).getChild("tail" + (i + 1));
        }
        sides = List.of(Side.of("right", 1, chest, hips, head), Side.of("left", -1, chest, hips, head));
        parts = root.getAllParts().toList();
    }

    private static float mix(float weight, float from, float to) {
        return from + (to - from) * weight;
    }

    public void setup(DragonPose pose) {
        parts.forEach(ModelPart::resetPose);
        float air = 1.0F - pose.ground;
        float hover = air * (1.0F - pose.speed);
        float breath = Mth.sin(pose.age * 0.07F);
        bodyPitch = air * pose.pitch - hover * 0.42F - pose.hold * 0.18F - pose.roar * air * 0.25F;
        bodyPitch = bodyPitch * (1.0F - pose.ride * 0.65F) - pose.ground * (pose.dance * 0.95F + pose.play * 0.80F + pose.sit * 0.55F);
        bodyRoll = pose.roll * air;
        float beat = Mth.sin(pose.flap);
        bodyRise = -beat * air * (0.12F + 0.22F * (1.0F - pose.speed)) + pose.walk * Mth.abs(Mth.sin(pose.stride)) * 0.06F
                + pose.sleep * SLEEP_DROP;
        float beats = pose.dancing / BEAT * Mth.PI;
        bodyRise = bodyRise * (1.0F - pose.ride * 0.8F) + pose.ground * (pose.sit * 0.22F + pose.play * 0.10F - pose.dance * (0.42F + 0.10F * Mth.abs(Mth.sin(beats))));
        chest.yScale = 1.0F + breath * (0.008F + pose.sleep * 0.03F);
        chest.zRot = pose.walk * Mth.sin(pose.stride) * 0.04F;
        chest.zRot += pose.dance * Mth.sin(beats) * 0.12F;
        chest.yRot = pose.dance * Mth.sin(beats * 0.5F) * 0.16F;
        hips.zRot = -chest.zRot * 1.5F;
        hips.xRot = hover * 0.12F;
        mood(pose);
        neckAndHead(pose, air, breath);
        tail(pose, air);
        for (Side side : sides) {
            legs(side, pose, air, hover);
            wing(side, pose, air, beat);
            face(side, pose);
        }
    }

    /** Limp. Turns are relative to the torso: 0 torso, 1 head, 2 and 3 arms, 4 and 5 wings, 6 and 7 hind legs (left first), 8 neck, 9 tail. */
    public void corpse(Quaternionf[] turns) {
        parts.forEach(ModelPart::resetPose);
        bodyPitch = 0.0F;
        bodyRoll = 0.0F;
        bodyRise = 0.0F;
        bend(turns[8], 0.0F, neck[0], neck[1], neck[2]);
        Quaternionf nod = new Quaternionf(turns[8]).conjugate().mul(turns[1]);
        bend(nod, 0.0F, neck[3], neck[4], neck[5], head);
        bend(turns[9], 0.0F, tail[0], tail[1], tail[2]);
        jaw.xRot = 0.30F;
        for (Side side : sides) {
            int left = side.side < 0 ? 0 : 1;
            bend(turns[2 + left], 0.75F, side.arm);
            side.forearm.xRot = -2.25F;
            side.hand.xRot = 1.45F;
            bend(turns[6 + left], -1.05F, side.thigh);
            side.shin.xRot = 1.05F;
            bend(turns[4 + left], 0.0F, side.wing);
            // Where the shoulder hangs down, the outer wing lies flat on the ground.
            side.wingMid.zRot = -side.wing.zRot * 0.95F;
            side.wingTip.zRot = side.side * 0.03F;
            side.lid.yScale = 3.6F;
        }
    }

    /** Spreads a turn over a chain of parts. */
    private static void bend(Quaternionf turn, float rest, ModelPart... chain) {
        Vector3f angles = new Quaternionf().slerp(turn, 1.0F / chain.length).rotateX(rest).getEulerAnglesZYX(new Vector3f());
        for (ModelPart part : chain) {
            part.xRot = angles.x;
            part.yRot = angles.y;
            part.zRot = angles.z;
        }
    }

    /** Mouth wide open for two seconds, every fifteen. */
    private static float yawn(DragonPose pose) {
        float cycle = pose.age % 300.0F;
        return cycle < 44.0F ? Mth.sin(cycle / 44.0F * Mth.PI) * Math.max(pose.bored * 0.8F, pose.tired) * (1.0F - Math.min(1.0F, pose.mouth * 4.0F)) : 0.0F;
    }

    /** Excited she cannot keep still. */
    private void mood(DragonPose pose) {
        bodyRise -= pose.excited * pose.ground * (1.0F - pose.play) * (1.0F - pose.walk) * Mth.abs(Mth.sin(pose.age * 0.30F)) * 0.07F;
        chest.yRot += pose.dollSwing * 0.10F;
        chest.zRot += pose.dollSwing * 0.05F;
    }

    private void neckAndHead(DragonPose pose, float air, float breath) {
        // Straight at somebody's face for healing, gazing and biting; otherwise an S that only turns the head.
        float straight = Math.min(1.0F, Math.max(Math.max(Math.max(pose.heal, pose.feed), pose.gaze * 0.8F),
                Math.max(pose.bite, (pose.chew + pose.savour + pose.spit + pose.delight) * 0.55F)));
        float proud = mix(air, 1.0F, 0.45F) * (1.0F - pose.sad * 0.45F) * (1.0F - pose.protective * 0.35F) * (1.0F - pose.angry * 0.25F)
                * (1.0F - pose.tired * 0.40F) * (1.0F - pose.bored * 0.18F) + pose.roar * 0.35F + pose.excited * 0.06F;
        float yaw = pose.lookYaw;
        float level = -bodyPitch;
        for (int i = 0; i < NECK; i++) {
            float idle = PROUD[i] * proud + breath * 0.012F + level * 0.10F;
            float aimed = i == 0 ? pose.reachPitch + level : i == 1 ? -0.10F : i == NECK - 1 ? 0.10F : 0.0F;
            neck[i].xRot = mix(straight, idle, aimed) + pose.neckPitch[i] + pose.angry * (i < 3 ? 0.10F : -0.06F);
            neck[i].yRot = mix(straight, yaw * 0.115F, i == 0 ? yaw * 0.7F : yaw * 0.06F) + pose.neckYaw[i];
            neck[i].zRot = Mth.sin(pose.age * 0.05F + i * 0.5F) * 0.012F;
        }
        for (int i = 0; i < NECK; i++) {
            neck[i].xRot = mix(pose.sleep, neck[i].xRot, mix(pose.cuddle, ASLEEP[i], CUDDLING[i]));
            neck[i].yRot = mix(pose.sleep, neck[i].yRot, 0.24F + pose.cuddle * (i == 0 ? 0.62F : i == 1 ? 0.26F : -0.06F));
        }
        // Sitting or on her hind legs the neck still rises, and the head looks ahead or down at whoever she holds.
        float upright = pose.ground * Math.max(pose.dance, Math.max(pose.play, pose.sit));
        neck[0].xRot += upright * -bodyPitch * 0.75F;
        neck[0].xRot -= pose.play * 0.22F;
        neck[1].xRot += pose.playLick * 0.14F;
        neck[2].xRot += pose.playLick * 0.12F;
        neck[3].xRot += pose.playLick * 0.04F;
        if (pose.dance > 0.0F) {
            float beats = pose.dancing / BEAT * Mth.PI;
            for (int i = 0; i < NECK; i++) {
                neck[i].zRot += pose.dance * Mth.sin(beats - i * 0.35F) * 0.09F;
                neck[i].xRot += pose.dance * Mth.sin(beats * 2.0F - i * 0.4F) * 0.03F;
            }
        }
        // Low and straight ahead, so that a rider can see where they fly.
        for (int i = 0; i < NECK; i++) {
            neck[i].xRot = mix(pose.ride, neck[i].xRot, i == 0 ? 0.30F : i < 3 ? 0.04F : -0.08F);
            neck[i].yRot *= 1.0F - pose.ride * 0.6F;
        }
        // Down to the chorus plant and back, chewing.
        for (int i = 0; i < 3; i++) {
            neck[i].xRot += pose.eat * (0.10F + 0.03F * Mth.sin(pose.age * 0.16F));
        }
        float talk = pose.mouth;
        head.xRot = mix(straight, pose.lookPitch + level * 0.4F + (proud - 1.0F) * -0.12F, pose.lookPitch * 0.15F) + Mth.sin(pose.age * 0.23F) * 0.03F * Math.min(1.0F, talk * 3.0F)
                - pose.roar * 0.55F + pose.sad * 0.22F;
        float free = 1.0F - Math.min(1.0F, pose.play + straight);
        head.yRot = yaw * mix(straight, 0.31F, 0.05F);
        head.zRot = pose.curious * 0.26F + pose.gaze * 0.12F + Mth.sin(pose.age * 0.11F) * 0.04F * pose.happy;
        jaw.xRot = 0.03F + talk * 0.42F + pose.roar * 0.85F + pose.bite * 0.75F + pose.angry * 0.10F + pose.heal * 0.38F;
        jaw.xRot += pose.eat * (0.22F + 0.20F * Mth.sin(pose.age * 0.75F));
        head.xRot += pose.play * 0.16F + pose.eat * 0.05F * Mth.sin(pose.age * 0.75F);
        head.zRot += pose.dance * Mth.sin(pose.dancing / BEAT * Mth.PI) * 0.16F;
        // Bored she looks around, annoyed she looks past whoever talks to her, tired her head sinks again and again.
        head.xRot += pose.tired * (0.16F + 0.07F * Mth.sin(pose.age * 0.05F)) + pose.bored * 0.08F - pose.annoyed * 0.10F - pose.excited * 0.05F;
        head.yRot += free * (pose.bored * Mth.sin(pose.age * 0.028F) * 0.42F + pose.annoyed * 0.22F);
        head.zRot += pose.bored * 0.13F + pose.annoyed * -0.08F + pose.excited * Mth.sin(pose.age * 0.30F) * 0.06F + pose.dollSwing * 0.16F;
        // The chin rests on whoever she hugs, and her nose comes close to whoever she scolds.
        for (int i = 1; i < 4; i++) {
            neck[i].xRot += pose.hug * 0.10F + pose.scold * 0.07F;
        }
        head.xRot += pose.hug * 0.14F - pose.dollToss * 0.30F;
        head.zRot += pose.hug * 0.20F;
        float yawn = yawn(pose);
        jaw.xRot += yawn * 0.75F + pose.excited * 0.07F + pose.scold * 0.10F;
        head.xRot -= yawn * 0.25F;
        lick(pose);
        taste(pose);
        head.xRot = mix(pose.sleep, head.xRot, 0.02F);
        head.yRot = mix(pose.sleep, head.yRot, 0.15F);
        head.zRot = mix(pose.sleep, head.zRot, 0.10F);
        jaw.xRot = mix(pose.sleep, jaw.xRot, 0.02F + talk * 0.2F);
    }

    /** Food from a hand: she takes it carefully, and then every kind of food has its own way down. */
    private void taste(DragonPose pose) {
        float time = pose.age;
        jaw.xRot += pose.feed * pose.gape * 0.52F;
        tongue.z -= pose.feed * pose.gape * 2.0F;
        // Slowly from one side to the other, like a cow.
        jaw.xRot += pose.chew * (0.12F + 0.12F * Mth.sin(time * 0.45F));
        jaw.yRot += pose.chew * Mth.cos(time * 0.45F) * 0.16F;
        head.zRot += pose.chew * Mth.sin(time * 0.10F) * 0.14F;
        // Head up, and a lump wanders down her neck.
        float thrown = pose.gulp * Mth.clamp(Math.min(pose.swallow * 2.0F + 1.8F, 2.2F - pose.swallow * 1.4F), 0.0F, 1.0F);
        for (int i = 0; i < NECK; i++) {
            neck[i].xRot -= thrown * 0.09F;
            float lump = pose.gulp * Math.max(0.0F, 1.0F - Math.abs(pose.swallow * NECK - (NECK - 1 - i)) / 1.3F);
            neck[i].xScale = neck[i].yScale = 1.0F + lump * 0.32F;
            neck[i].zRot += pose.delight * Mth.sin(time * 0.22F - i * 0.5F) * 0.09F + pose.spit * Mth.sin(time * 1.1F - i * 0.3F) * 0.03F;
        }
        head.xRot -= thrown * 0.75F;
        jaw.xRot += thrown * (0.16F + 0.22F * Mth.sin(time * 0.9F));
        // Around her lips from side to side.
        float out = 0.5F - 0.5F * Mth.cos(time * 0.39F);
        tongue.z -= (pose.savour * out + pose.spit * 0.8F) * 3.6F;
        tongue.zScale += (pose.savour * out + pose.spit * 0.8F) * 0.9F;
        tongue.yRot += pose.savour * Mth.sin(time * 0.195F) * 0.75F;
        tongue.xRot += pose.savour * out * -0.25F + pose.spit * 0.45F;
        jaw.xRot += pose.savour * 0.20F + pose.spit * (0.50F + 0.06F * Mth.sin(time * 1.4F));
        head.zRot += pose.savour * Mth.sin(time * 0.195F) * 0.12F;
        // No, no, no.
        head.yRot += pose.spit * Mth.sin(time * 1.1F) * 0.42F;
        head.xRot += pose.spit * 0.24F;
        // Her favorite: head and neck draw circles.
        head.zRot += pose.delight * Mth.sin(time * 0.22F) * 0.32F;
        head.xRot += pose.delight * (Mth.cos(time * 0.22F) * 0.16F - 0.12F);
        jaw.xRot += pose.delight * (0.14F + 0.12F * Mth.sin(time * 0.6F));
    }

    /** First from the chin to the forehead, then over the cheek, last over the top of the head. */
    private void lick(DragonPose pose) {
        float licking = Math.max(pose.heal, pose.playLick);
        float out = Mth.sin(pose.stroke * Mth.PI) * licking;
        float sweep = Mth.sin(pose.stroke * Mth.TWO_PI) * licking;
        jaw.xRot += pose.playLick * 0.38F;
        // The mouth is at eye level and wide open, so that whoever is licked sees her face and her tongue.
        neck[0].xRot -= pose.heal * 0.05F;
        jaw.xRot += out * 0.16F;
        tongue.z -= out * 4.0F;
        tongue.zScale = 1.0F + out * 1.35F;
        tongue.xScale = 1.0F + licking * 0.35F;
        tongue.xRot = -out * 0.30F + sweep * 0.28F;
        switch (pose.lick) {
            case 0 -> head.xRot += sweep * 0.12F;
            case 1 -> {
                head.yRot += sweep * 0.14F;
                head.zRot += out * 0.22F;
                tongue.yRot = sweep * 0.25F;
            }
            default -> {
                neck[0].xRot -= out * 0.05F;
                head.xRot -= sweep * 0.08F;
                tongue.xRot = -out * 0.10F + sweep * 0.20F;
            }
        }
    }

    private void tail(DragonPose pose, float air) {
        float lash = pose.angry * 0.16F + pose.happy * 0.10F + pose.walk * 0.05F + pose.excited * 0.17F + pose.annoyed * 0.07F;
        float tempo = 0.045F + pose.angry * 0.10F + pose.happy * 0.10F + pose.excited * 0.26F + pose.annoyed * 0.16F;
        for (int i = 0; i < TAIL; i++) {
            float wave = Mth.sin(pose.age * tempo - i * 0.45F);
            tail[i].yRot = wave * (0.035F + lash) - pose.roll * air * 0.06F + pose.tailYaw[i];
            // Lies down on the ground behind her, and hangs behind her in the air.
            float rest = i == 0 ? -0.62F : i == 1 ? -0.25F : i < 5 ? 0.13F : i == 5 ? 0.20F : i == 6 ? 0.12F : 0.03F;
            float fly = Mth.sin(pose.flap - i * 0.5F) * 0.05F - pose.speed * 0.01F - (1.0F - pose.speed) * 0.05F;
            tail[i].xRot = mix(air, rest, fly) + pose.tailPitch[i];
            if (i == 0) {
                // Upright she still leaves the tail on the ground.
                tail[i].xRot += pose.ground * (pose.dance + pose.play + pose.sit) * -bodyPitch * 0.8F;
            }
            tail[i].yRot += pose.dance * Mth.sin(pose.dancing / BEAT * Mth.PI - i * 0.45F) * 0.13F;
            float lying = i == 0 ? -0.30F : i == 1 ? -0.05F : i == 2 ? 0.22F : i == 3 ? 0.13F : 0.0F;
            tail[i].xRot = mix(pose.sleep, tail[i].xRot, lying);
            tail[i].yRot = mix(pose.sleep, tail[i].yRot, 0.24F + wave * 0.01F);
        }
    }

    private void legs(Side side, DragonPose pose, float air, float hover) {
        int s = side.side;
        // Diagonal steps: the right arm moves together with the left thigh.
        float phase = pose.stride + (s > 0 ? 0.0F : Mth.PI);
        float swing = Mth.sin(phase) * pose.walk;
        float lift = Math.max(0.0F, Mth.cos(phase)) * pose.walk;
        float back = Mth.sin(phase + Mth.PI) * pose.walk;
        float backLift = Math.max(0.0F, Mth.cos(phase + Mth.PI)) * pose.walk;
        float grab = Math.max(pose.reach, pose.hold);
        side.arm.xRot = mix(air, swing * 0.42F, 0.75F - hover * 0.45F);
        side.forearm.xRot = mix(air, -lift * 0.55F, -1.35F + hover * 0.45F);
        side.hand.xRot = mix(air, lift * 0.45F, 1.0F);
        side.thigh.xRot = mix(air, back * 0.40F, 1.05F - hover * 0.65F);
        side.shin.xRot = mix(air, backLift * 0.50F, 0.35F + hover * 0.25F);
        side.foot.xRot = mix(air, -backLift * 0.25F, 0.75F);
        side.arm.zRot = s * 0.04F;
        // On her haunches: the hind legs fold under her, the front limbs stay straight.
        float haunches = pose.ground * Math.min(1.0F, pose.sit + pose.play);
        side.thigh.xRot = mix(haunches, side.thigh.xRot, -1.32F - bodyPitch);
        side.thigh.yRot = s * haunches * 0.22F;
        side.shin.xRot = mix(haunches, side.shin.xRot, 1.38F);
        side.foot.xRot = mix(haunches, side.foot.xRot, -0.06F);
        side.arm.xRot = mix(pose.ground * pose.sit, side.arm.xRot, -bodyPitch + 0.03F);
        dance(side, pose);
        side.arm.xRot = mix(pose.sleep, side.arm.xRot, 0.75F);
        side.forearm.xRot = mix(pose.sleep, side.forearm.xRot, -2.25F);
        side.hand.xRot = mix(pose.sleep, side.hand.xRot, 1.45F);
        side.thigh.xRot = mix(pose.sleep, side.thigh.xRot, -1.05F);
        side.shin.xRot = mix(pose.sleep, side.shin.xRot, 1.05F);
        side.foot.xRot = mix(pose.sleep, side.foot.xRot, 0.0F);
        // Along the ground around whoever sleeps in front of her chest.
        side.arm.xRot = mix(pose.cuddle, side.arm.xRot, -1.12F);
        side.arm.yRot = mix(pose.cuddle, side.arm.yRot, s * 0.30F);
        side.forearm.xRot = mix(pose.cuddle, side.forearm.xRot, -0.42F);
        side.forearm.zRot = mix(pose.cuddle, side.forearm.zRot, -s * 0.86F);
        side.hand.xRot = mix(pose.cuddle, side.hand.xRot, 1.20F);
        side.hand.zRot = mix(pose.cuddle, side.hand.zRot, -s * 0.30F);
        // Both front limbs reach out, then close around somebody.
        side.arm.xRot = mix(grab, side.arm.xRot, mix(pose.hold, -1.25F, -1.12F) - bodyPitch);
        side.forearm.xRot = mix(grab, side.forearm.xRot, mix(pose.hold, -0.25F, -0.42F));
        side.hand.xRot = mix(grab, side.hand.xRot, mix(pose.hold, -0.7F, 0.25F));
        side.arm.yRot += grab * s * mix(pose.hold, -0.12F, 0.20F);
        side.forearm.zRot += pose.hold * -s * 0.10F;
        side.hand.zRot += pose.hold * -s * 0.55F;
        // Held up in front of her face.
        side.arm.xRot = mix(pose.play, side.arm.xRot, -1.26F - bodyPitch);
        side.forearm.xRot = mix(pose.play, side.forearm.xRot, -0.22F);
        side.hand.xRot = mix(pose.play, side.hand.xRot, 0.20F);
        side.arm.yRot += pose.play * s * 0.16F;
        side.hand.zRot += pose.play * -s * 0.50F;
        side.arm.yRot += pose.dollSwing * -0.24F;
        side.arm.xRot -= pose.dollToss * 0.42F;
        // Around the player, one hand over the other.
        side.arm.xRot = mix(pose.hug, side.arm.xRot, -0.86F - bodyPitch);
        side.arm.yRot = mix(pose.hug, side.arm.yRot, s * 0.16F);
        side.forearm.xRot = mix(pose.hug, side.forearm.xRot, -0.62F);
        side.forearm.zRot = mix(pose.hug, side.forearm.zRot, -s * 0.78F);
        side.hand.xRot = mix(pose.hug, side.hand.xRot, -0.15F);
        side.hand.zRot = mix(pose.hug, side.hand.zRot, -s * 0.85F);
    }

    /** Upright on her hind legs, both front limbs wide open: they wave in turn, and she steps from one foot to the other. */
    private void dance(Side side, DragonPose pose) {
        int s = side.side;
        float weight = pose.ground * pose.dance;
        if (weight <= 0.0F) {
            return;
        }
        float beats = pose.dancing / BEAT * Mth.PI;
        float wave = Mth.sin(beats + (s > 0 ? 0.0F : Mth.PI));
        float step = Math.max(0.0F, wave);
        side.arm.xRot = mix(weight, side.arm.xRot, -bodyPitch * 0.35F);
        side.arm.zRot = mix(weight, side.arm.zRot, s * (1.52F + wave * 0.42F));
        side.forearm.xRot = mix(weight, side.forearm.xRot, -0.12F);
        side.forearm.zRot = weight * s * (0.18F + Mth.sin(beats - 0.7F + (s > 0 ? 0.0F : Mth.PI)) * 0.40F);
        side.hand.xRot = mix(weight, side.hand.xRot, 0.0F);
        side.hand.zRot = weight * s * (-0.55F + Mth.sin(beats - 1.4F + (s > 0 ? 0.0F : Mth.PI)) * 0.35F);
        side.thigh.xRot = mix(weight, side.thigh.xRot, -bodyPitch - 0.12F - step * 0.42F);
        side.thigh.zRot = weight * s * 0.10F;
        side.shin.xRot = mix(weight, side.shin.xRot, 0.20F + step * 0.75F);
        side.foot.xRot = mix(weight, side.foot.xRot, -0.08F - step * 0.20F);
    }

    private void wing(Side side, DragonPose pose, float air, float beat) {
        int s = side.side;
        float glide = pose.speed * Math.max(0.0F, 1.0F - Math.max(0.0F, pose.climb) * 1.5F);
        float power = mix(glide, 0.85F, 0.42F);
        float open = Math.min(1.0F, air + pose.roar + pose.shield);
        float raise = pose.happy * 0.12F * (1.0F + Mth.sin(pose.age * 0.35F) * 0.5F) + pose.angry * 0.30F + pose.protective * 0.22F;
        // Flight: the outer sections follow the inner one a moment later.
        float up = 0.18F + beat * power;
        float middle = -0.18F + Mth.sin(pose.flap - 0.75F) * power * 0.55F;
        float tip = -0.10F + Mth.sin(pose.flap - 1.45F) * power * 0.55F;
        float sweep = 0.12F + pose.speed * 0.22F;
        // Roar: both wings high and wide. Shield: forward and down like a tent.
        up = mix(pose.roar, up, 0.95F + Mth.sin(pose.age * 0.6F) * 0.04F);
        middle = mix(pose.roar, middle, -0.30F);
        tip = mix(pose.roar, tip, -0.25F);
        sweep = mix(pose.roar, sweep, 0.10F);
        up = mix(pose.shield, up, 0.52F);
        middle = mix(pose.shield, middle, -0.75F);
        tip = mix(pose.shield, tip, -0.70F);
        sweep = mix(pose.shield, sweep, -0.85F);
        // While she dances the wings hang half open behind her.
        float show = pose.ground * pose.dance;
        open = Math.max(open, show * 0.75F);
        up = mix(show, up, 0.10F + Mth.sin(pose.dancing / BEAT * Mth.PI + (s > 0 ? 0.0F : Mth.PI)) * 0.16F);
        middle = mix(show, middle, -0.35F);
        tip = mix(show, tip, -0.40F);
        sweep = mix(show, sweep, 0.55F);
        // The wing on the side of her guest is a blanket.
        float blanket = s > 0 ? pose.rest : 0.0F;
        open = Math.max(open, blanket * 0.80F);
        up = mix(blanket, up, -0.12F);
        middle = mix(blanket, middle, -0.22F);
        tip = mix(blanket, tip, -0.25F);
        sweep = mix(blanket, sweep, -0.35F);
        // Standing: the bones fold into a Z beside the body, the skin hangs down and gathers.
        side.wing.xRot = mix(open, -1.32F + raise * 0.3F, 0.0F);
        side.wing.yRot = s * mix(open, 0.98F - raise * 0.6F, sweep);
        side.wing.zRot = s * mix(open, 0.62F + raise, up);
        side.wingMid.yRot = s * mix(open, 1.72F - raise * 0.8F, 0.04F);
        side.wingMid.zRot = s * mix(open, 0.05F, middle);
        side.wingTip.yRot = s * mix(open, -0.55F, 0.10F + pose.speed * 0.12F);
        side.wingTip.zRot = s * mix(open, 0.0F, tip);
        side.wing.zScale = mix(open, 0.55F, 1.0F);
        side.wingMid.zScale = mix(open, 0.62F, 1.0F);
        side.wingTip.zScale = mix(open, 0.62F, 1.0F);
    }

    private void face(Side side, DragonPose pose) {
        int s = side.side;
        float cycle = pose.age % 110.0F;
        float blink = cycle < 6.0F ? Mth.sin(cycle / 6.0F * Mth.PI) : 0.0F;
        float close = Math.max(blink, Math.max(pose.happy * 0.42F, Math.max(pose.gaze * 0.30F, pose.heal * 0.40F)));
        close = Math.max(close, Math.max(pose.bored * 0.42F, Math.max(pose.tired * 0.62F, Math.max(pose.annoyed * 0.34F, Math.max(pose.hug * 0.85F, Math.max(pose.savour * 0.9F, pose.chew * 0.4F))))));
        close = Math.max(close * (1.0F - pose.excited), Math.max(blink, yawn(pose) * 0.9F));
        close = mix(pose.sleep, close, 1.0F);
        side.lid.yScale = 1.0F + close * 2.6F + pose.angry * 0.5F + pose.sad * 0.5F;
        side.lid.xRot = pose.angry * 0.38F - pose.sad * 0.32F + pose.annoyed * 0.30F - pose.tired * 0.14F;
        side.ear.yRot += s * (pose.angry * 0.45F - pose.curious * 0.30F + pose.annoyed * 0.50F - pose.excited * 0.25F);
        side.ear.zRot += s * (pose.happy * 0.25F - pose.sad * 0.65F - pose.tired * 0.60F - pose.bored * 0.25F
                + pose.excited * (0.30F + 0.12F * Mth.sin(pose.age * 0.6F)) + Mth.sin(pose.age * 0.09F) * 0.05F);
        side.cheek.yRot += s * pose.angry * -0.35F;
    }

    public void render(PoseStack stack, VertexConsumer buffer, int light, int overlay, float red, float green, float blue, float alpha) {
        stack.pushPose();
        stack.translate(0.0F, bodyRise - BODY_HEIGHT, 0.0F);
        stack.mulPose(Axis.ZP.rotation(bodyRoll));
        stack.mulPose(Axis.XP.rotation(bodyPitch));
        stack.translate(0.0F, BODY_HEIGHT, 0.0F);
        root.render(stack, buffer, light, overlay, red, green, blue, alpha);
        stack.popPose();
    }
}
