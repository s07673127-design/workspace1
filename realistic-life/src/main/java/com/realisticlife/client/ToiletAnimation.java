package com.realisticlife.client;

import com.realisticlife.config.ClientConfig;
import com.realisticlife.life.PlayerLife;
import com.realisticlife.toilet.ToiletInteraction;
import com.realisticlife.toilet.ToiletNeed;
import com.realisticlife.toilet.ToiletPose;
import forge.net.conczin.mca.MCAClient;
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
    private static final float BLEND_TICKS = 6.0F;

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

    /** How far the whole figure sinks, in blocks. */
    public static float drop(Player player, float partialTick) {
        PlayerLife life = active(player);
        if (life == null) {
            return 0.0F;
        }
        float drop = life.pose().drop(life.action());
        return drop * blend(life, player.tickCount + partialTick) * scale(player);
    }

    /** Size of the drawn figure compared to a normal player; characters of MCA can be taller or shorter. */
    public static float scale(Player player) {
        return MCAClient.getGeneticsPlayerData(player.getUUID()).map(VillagerLike::getRawScaleFactor).orElse(1.0F);
    }

    public static void apply(PlayerModel<?> model, LivingEntity entity, float age) {
        PlayerLife life = active(entity);
        if (life == null) {
            return;
        }
        float blend = blend(life, age);
        ToiletPose pose = life.pose();
        float breath = Mth.sin(age * 0.09F) * 0.03F;
        float sway = Mth.sin(age * 0.045F) * 0.035F;
        // An occasional look to the side and a nod keep the figure alive.
        float glance = Mth.sin(age * 0.021F) * Math.max(0.0F, Mth.sin(age * 0.05F)) * 0.45F;
        float lean = 0.0F;
        switch (pose) {
            case STANDING -> {
                // Upright, feet apart, hands on the hips.
                turn(model.rightLeg, 0.0F, 0.0F, 0.10F, blend);
                turn(model.leftLeg, 0.0F, 0.0F, -0.10F, blend);
                turn(model.rightArm, 0.35F, -0.6F, 0.42F + breath + sway, blend);
                turn(model.leftArm, 0.35F, 0.6F, -0.42F - breath + sway, blend);
            }
            case SITTING -> {
                if (life.action() == ToiletNeed.URINATION) {
                    // Relaxed on the ground: leaning back on both hands, one leg stretched out to the side.
                    lean = -0.30F + breath;
                    turn(model.rightLeg, -1.50F, 0.62F, 0.0F, blend);
                    turn(model.leftLeg, -1.44F, -0.16F, 0.0F, blend);
                    turn(model.rightArm, 0.72F, 0.0F, 0.32F, blend);
                    turn(model.leftArm, 0.66F, 0.0F, -0.26F, blend);
                } else {
                    // Like on a low stool: feet on the ground, forearms on the thighs.
                    lean = 0.24F + breath + strain(life, age);
                    turn(model.rightLeg, -1.08F, 0.26F, 0.0F, blend);
                    turn(model.leftLeg, -1.08F, -0.26F, 0.0F, blend);
                    turn(model.rightArm, -0.88F + breath, -0.10F, 0.0F, blend);
                    turn(model.leftArm, -0.88F - breath, 0.10F, 0.0F, blend);
                }
            }
            case SQUATTING -> {
                // Deep squat: hips back, knees apart, body bent forward, arms resting on the knees.
                lean = 0.42F + breath + (life.action() == ToiletNeed.DEFECATION ? strain(life, age) : 0.0F);
                turn(model.rightLeg, -1.02F, 0.52F, 0.0F, blend);
                turn(model.leftLeg, -1.02F, -0.52F, 0.0F, blend);
                turn(model.rightArm, -1.12F + breath, 0.22F, 0.10F, blend);
                turn(model.leftArm, -1.12F - breath, -0.22F, -0.10F, blend);
            }
        }
        turn(model.body, lean, pose == ToiletPose.STANDING ? sway : 0.0F, 0.0F, blend);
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

    /** A short bend of the body whenever a lump falls. */
    private static float strain(PlayerLife life, float age) {
        float result = 0.0F;
        for (int lump = 0; lump < ToiletInteraction.LUMPS; lump++) {
            float time = (age - life.animationStart() - ToiletInteraction.lumpTick(lump, life.actionDuration()) + 14.0F) / 18.0F;
            result += time > 0.0F && time < 1.0F ? Mth.sin(time * Mth.PI) * 0.14F : 0.0F;
        }
        return result;
    }

    private static void turn(ModelPart part, float x, float y, float z, float blend) {
        part.xRot = Mth.lerp(blend, part.xRot, x);
        part.yRot = Mth.lerp(blend, part.yRot, y);
        part.zRot = Mth.lerp(blend, part.zRot, z);
    }
}
