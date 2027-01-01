package com.realisticlife.client;

import com.realisticlife.config.ClientConfig;
import com.realisticlife.life.PlayerLife;
import com.realisticlife.toilet.ToiletInteraction;
import com.realisticlife.toilet.ToiletNeed;
import com.realisticlife.toilet.ToiletPose;
import forge.net.conczin.mca.MCAClient;
import forge.net.conczin.mca.client.model.PlayerEntityExtendedModel;
import forge.net.conczin.mca.entity.VillagerLike;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * The three toilet poses. They are applied after everybody else has posed the model and only while an interaction runs.
 * The model is posed from scratch every frame, so the usual animation is back in the frame after the interaction.
 */
public final class ToiletAnimation {
    private static final float BLEND_TICKS = 11.0F;

    private ToiletAnimation() {
    }

    private static PlayerLife active(LivingEntity entity) {
        if (!(entity instanceof Player player) || !ClientConfig.TOILET_ANIMATIONS.get()) {
            return null;
        }
        PlayerLife life = PlayerLife.get(player);
        return life == null || life.action() == null || !life.isAdult() ? null : life;
    }

    private static float blend(PlayerLife life, float age) {
        float t = Mth.clamp((age - life.animationStart()) / BLEND_TICKS, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    /** How far the whole figure sinks, in blocks. Follows the bent legs, so the feet stay on the ground. */
    public static float drop(Player player, float partialTick) {
        PlayerLife life = active(player);
        if (life == null) {
            return 0.0F;
        }
        float age = player.tickCount + partialTick;
        float blend = blend(life, age);
        Legs legs = Legs.of(life);
        return (24.0F - legs.reach(blend, lean(life, age) * blend)) / 16.0F * 0.9375F * scale(player);
    }

    /** Height of the lower end of the body above the feet, in blocks. */
    public static float seat(Player player, float partialTick) {
        PlayerLife life = active(player);
        if (life == null) {
            return 0.7F;
        }
        float age = player.tickCount + partialTick;
        float blend = blend(life, age);
        float lean = lean(life, age) * blend;
        return (Legs.of(life).reach(blend, lean) - 12.0F * Mth.cos(lean)) / 16.0F * 0.9375F * scale(player);
    }

    /** Angles of the thighs and knees; the feet are where these put them. */
    private record Legs(float rightHip, float rightKnee, float leftHip, float leftKnee) {
        static Legs of(PlayerLife life) {
            return switch (life.pose()) {
                case STANDING -> new Legs(0.0F, 0.0F, -0.34F, 0.52F);
                case SITTING -> new Legs(-1.46F, 1.40F, -1.40F, 1.46F);
                case SQUATTING -> new Legs(-1.72F, 2.02F, -1.72F, 2.02F);
            };
        }

        /** Height of the lower foot below the neck, in pixels. */
        float reach(float blend, float lean) {
            return 12.0F * Mth.cos(lean)
                    + Math.max(length(rightHip * blend, rightKnee * blend), length(leftHip * blend, leftKnee * blend));
        }

        private static float length(float hip, float knee) {
            return 6.0F * Mth.cos(hip) + 6.0F * Mth.cos(hip + knee) + 2.0F * Mth.abs(Mth.sin(hip + knee));
        }
    }

    private static float lean(PlayerLife life, float age) {
        float strain = life.action() == ToiletNeed.DEFECATION ? strain(life, age) : 0.0F;
        return switch (life.pose()) {
            case STANDING -> 0.0F;
            case SITTING -> 0.36F + breath(age) + strain;
            case SQUATTING -> 0.30F + breath(age) + strain;
        };
    }

    private static float breath(float age) {
        return Mth.sin(age * 0.09F) * 0.025F;
    }

    /** Size of the drawn figure compared to a normal player; characters of MCA can be taller or shorter. */
    public static float scale(Player player) {
        return MCAClient.getGeneticsPlayerData(player.getUUID()).map(VillagerLike::getRawScaleFactor).orElse(1.0F);
    }

    public static void apply(PlayerModel<?> model, LivingEntity entity, float age) {
        PlayerLife life = active(entity);
        if (life == null) {
            // The game uses one model for all players.
            Joints.straighten(model);
            return;
        }
        float blend = blend(life, age);
        ToiletPose pose = life.pose();
        float breath = breath(age);
        float sway = Mth.sin(age * 0.045F) * 0.035F;
        // An occasional look to the side and a nod keep the figure alive.
        float glance = Mth.sin(age * 0.021F) * Math.max(0.0F, Mth.sin(age * 0.05F)) * 0.45F;
        float lean = lean(life, age) * blend;
        Legs legs = Legs.of(life);
        switch (pose) {
            case STANDING -> {
                // Relaxed: the weight on one leg, the other knee loose, hands on the hips with bent elbows.
                turn(model.rightLeg, legs.rightHip(), 0.0F, 0.05F, blend);
                turn(model.leftLeg, legs.leftHip(), -0.28F, -0.05F, blend);
                arm(model.rightArm, 0.62F + breath, -1.15F + sway, 0.0F, -1.05F, blend);
                arm(model.leftArm, 0.62F - breath, 1.15F + sway, 0.0F, -1.05F, blend);
            }
            case SITTING -> {
                // Like on a toilet: bent forward, shins upright, hands beside the hips.
                turn(model.rightLeg, legs.rightHip(), 0.16F, 0.0F, blend);
                turn(model.leftLeg, legs.leftHip(), -0.16F, 0.0F, blend);
                arm(model.rightArm, 0.46F + breath, -0.10F, 0.12F, -0.95F, blend);
                arm(model.leftArm, 0.46F - breath, 0.10F, -0.12F, -0.95F, blend);
            }
            case SQUATTING -> {
                // Deep squat: back upright, knees apart, elbows on the knees and hands together below the chin.
                turn(model.rightLeg, legs.rightHip(), 0.50F, 0.0F, blend);
                turn(model.leftLeg, legs.leftHip(), -0.50F, 0.0F, blend);
                arm(model.rightArm, -0.80F + breath, -0.50F, 0.0F, -1.45F, blend);
                arm(model.leftArm, -0.80F + breath, 0.50F, 0.0F, -1.45F, blend);
            }
        }
        Joints.bend(model.rightLeg, legs.rightKnee() * blend);
        Joints.bend(model.leftLeg, legs.leftKnee() * blend);
        Joints.outer(model);
        turn(model.body, lean(life, age), pose == ToiletPose.STANDING ? sway : 0.0F, 0.0F, blend);
        // The body turns around the neck, so the legs have to follow its lower end.
        for (ModelPart leg : new ModelPart[]{model.rightLeg, model.leftLeg}) {
            leg.y = Mth.lerp(blend, leg.y, 12.0F * Mth.cos(lean));
            leg.z = Mth.lerp(blend, leg.z, 12.0F * Mth.sin(lean));
        }
        // The head keeps looking where the player looks.
        model.head.xRot += (breath + Math.max(0.0F, lean) * 0.25F) * blend;
        model.head.yRot += glance * blend;
        model.hat.copyFrom(model.head);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.jacket.copyFrom(model.body);
    }

    /** A slow bend of the body for each push. */
    private static float strain(PlayerLife life, float age) {
        float result = 0.0F;
        // The first lump of each of the three pushes.
        for (int lump : new int[]{0, 3, 5}) {
            float time = (age - life.animationStart() - ToiletInteraction.lumpTick(lump, life.actionDuration()) + 10.0F) / 30.0F;
            result += time > 0.0F && time < 1.0F ? Mth.sin(time * Mth.PI) * 0.12F : 0.0F;
        }
        return result;
    }

    /** Moves the chest of MCA's figure to its place on the leaning body. */
    public static void alignChest(PlayerEntityExtendedModel<?> model, LivingEntity entity) {
        if (active(entity) == null) {
            return;
        }
        float cos = Mth.cos(model.body.xRot);
        float sin = Mth.sin(model.body.xRot);
        for (ModelPart part : new ModelPart[]{model.breasts, model.breastsWear}) {
            float y = part.y;
            float z = part.z;
            part.y = y * cos - z * sin;
            part.z = y * sin + z * cos;
        }
    }

    private static void arm(ModelPart part, float x, float y, float z, float elbow, float blend) {
        turn(part, x, y, z, blend);
        Joints.bend(part, elbow * blend);
    }

    private static void turn(ModelPart part, float x, float y, float z, float blend) {
        part.xRot = Mth.lerp(blend, part.xRot, x);
        part.yRot = Mth.lerp(blend, part.yRot, y);
        part.zRot = Mth.lerp(blend, part.zRot, z);
    }
}
