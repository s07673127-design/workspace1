package com.realisticlife.client;

import com.realisticlife.config.ClientConfig;
import com.realisticlife.life.PlayerLife;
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
        float drop = switch (life.pose()) {
            case STANDING -> 0.0F;
            case SITTING -> 0.58F;
            case SQUATTING -> 0.27F;
        };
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
        switch (pose) {
            case STANDING -> {
                // Upright, feet apart, hands on the hips.
                turn(model.rightLeg, 0.0F, 0.0F, 0.10F, blend);
                turn(model.leftLeg, 0.0F, 0.0F, -0.10F, blend);
                turn(model.rightArm, 0.35F, -0.6F, 0.42F + breath + sway, blend);
                turn(model.leftArm, 0.35F, 0.6F, -0.42F - breath + sway, blend);
            }
            case SITTING -> {
                turn(model.rightLeg, -1.41F, 0.20F, 0.05F, blend);
                turn(model.leftLeg, -1.41F, -0.20F, -0.05F, blend);
                turn(model.rightArm, -0.75F + breath, 0.0F, 0.0F, blend);
                turn(model.leftArm, -0.75F - breath, 0.0F, 0.0F, blend);
            }
            case SQUATTING -> {
                turn(model.rightLeg, -0.95F, 0.45F, 0.0F, blend);
                turn(model.leftLeg, -0.95F, -0.45F, 0.0F, blend);
                model.rightLeg.z = Mth.lerp(blend, model.rightLeg.z, 4.0F);
                model.leftLeg.z = Mth.lerp(blend, model.leftLeg.z, 4.0F);
                turn(model.rightArm, -0.95F + breath + sway, 0.15F, 0.0F, blend);
                turn(model.leftArm, -0.95F - breath + sway, -0.15F, 0.0F, blend);
            }
        }
        float lean = pose == ToiletPose.STANDING ? 0.0F : 0.10F + breath * 0.5F;
        turn(model.body, lean, pose == ToiletPose.STANDING ? sway : 0.0F, 0.0F, blend);
        turn(model.head, lean + breath, glance, sway * 0.6F, blend);
        model.hat.copyFrom(model.head);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.jacket.copyFrom(model.body);
    }

    private static void turn(ModelPart part, float x, float y, float z, float blend) {
        part.xRot = Mth.lerp(blend, part.xRot, x);
        part.yRot = Mth.lerp(blend, part.yRot, y);
        part.zRot = Mth.lerp(blend, part.zRot, z);
    }
}
