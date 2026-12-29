package com.enderguardian.client;

import com.enderguardian.EnderGuardian;
import com.enderguardian.client.model.DragonModel;
import com.enderguardian.client.model.DragonPose;
import com.enderguardian.entity.DollMoves;
import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.DragonMotion;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.entity.Tasting;
import com.enderguardian.voice.Emotion;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class GuardianDragonRenderer extends EntityRenderer<GuardianDragon> {
    static final ResourceLocation TEXTURE = EnderGuardian.id("textures/entity/dragon.png");
    static final ResourceLocation GLOW = EnderGuardian.id("textures/entity/dragon_glow.png");

    private final DragonModel model;
    private final DragonPose pose = new DragonPose();

    GuardianDragonRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new DragonModel(context.bakeLayer(DragonModel.LAYER));
        shadowRadius = 2.2F;
    }

    @Override
    public void render(GuardianDragon dragon, float yaw, float partialTick, PoseStack stack, MultiBufferSource buffers, int light) {
        fill(pose, dragon, partialTick);
        model.setup(pose);
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180.0F - Mth.rotLerp(partialTick, dragon.yRotO, dragon.getYRot())));
        stack.scale(-GuardianDragon.SCALE, -GuardianDragon.SCALE, GuardianDragon.SCALE);
        model.render(stack, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), shimmer(light), OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        glow(model, stack, buffers, pose);
        stack.popPose();
        super.render(dragon, yaw, partialTick, stack, buffers, light);
    }

    /** Eyes and rings: a calm violet that pulses, brighter when she speaks, burning red when she is angry. */
    static void glow(DragonModel model, PoseStack stack, MultiBufferSource buffers, DragonPose pose) {
        float strength = Math.min(1.0F, 0.70F + Mth.sin(pose.age * 0.06F) * 0.08F + pose.mouth * 0.2F + pose.angry * 0.3F + pose.heal * 0.25F) * (1.0F - pose.sleep * 0.55F);
        model.render(stack, buffers.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, strength,
                strength * (1.0F - pose.angry * 0.85F), strength * (1.0F - pose.angry * 0.75F), 1.0F);
    }

    /** Her scales shine a little by themselves, otherwise nobody could see her in the dark of the End. */
    static int shimmer(int light) {
        return LightTexture.pack(Math.max(7, LightTexture.block(light)), LightTexture.sky(light));
    }

    private static void fill(DragonPose pose, GuardianDragon dragon, float partialTick) {
        DragonMotion motion = dragon.motion;
        pose.age = dragon.tickCount + partialTick;
        pose.ground = motion.ground(partialTick);
        pose.walk = motion.walk(partialTick);
        pose.stride = motion.stride(partialTick);
        pose.speed = motion.speed(partialTick);
        pose.climb = motion.climb(partialTick);
        pose.pitch = motion.pitch(partialTick);
        pose.roll = motion.roll(partialTick);
        pose.flap = motion.flap(partialTick);
        pose.lookYaw = motion.lookYaw(partialTick);
        pose.lookPitch = motion.lookPitch(partialTick);
        pose.reachPitch = motion.reachPitch(partialTick);
        pose.mouth = VoicePlayer.mouth(dragon);
        pose.roar = motion.action(DragonAction.ROAR, partialTick);
        pose.bite = motion.action(DragonAction.BITE, partialTick);
        pose.reach = motion.action(DragonAction.REACH, partialTick);
        pose.hold = motion.action(DragonAction.HOLD, partialTick);
        pose.gaze = motion.action(DragonAction.GAZE, partialTick);
        pose.heal = motion.action(DragonAction.HEAL, partialTick) + motion.action(DragonAction.LICK, partialTick);
        pose.stroke = motion.stroke(partialTick);
        pose.lick = motion.lick();
        pose.cuddle = motion.action(DragonAction.CUDDLE, partialTick);
        pose.rest = motion.action(DragonAction.REST, partialTick);
        pose.sleep = Math.min(1.0F, motion.action(DragonAction.SLEEP, partialTick) + pose.rest + pose.cuddle);
        pose.sit = motion.action(DragonAction.SIT, partialTick);
        pose.eat = motion.action(DragonAction.EAT, partialTick);
        pose.playLick = motion.action(DragonAction.PLAY_LICK, partialTick);
        pose.play = Math.min(1.0F, motion.action(DragonAction.PLAY, partialTick) + pose.playLick + motion.action(DragonAction.DOLL_SWING, partialTick)
                + motion.action(DragonAction.DOLL_TOSS, partialTick) + motion.action(DragonAction.HUG, partialTick) + motion.action(DragonAction.SCOLD, partialTick));
        pose.dollSwing = motion.action(DragonAction.DOLL_SWING, partialTick) * DollMoves.swing(motion.acting(partialTick));
        pose.dollToss = motion.action(DragonAction.DOLL_TOSS, partialTick) * DollMoves.toss(motion.acting(partialTick));
        pose.hug = motion.action(DragonAction.HUG, partialTick);
        pose.scold = motion.action(DragonAction.SCOLD, partialTick);
        pose.feed = motion.action(DragonAction.FEED, partialTick);
        pose.gape = Tasting.gape(motion.acting(partialTick));
        pose.chew = motion.action(DragonAction.CHEW, partialTick);
        pose.gulp = motion.action(DragonAction.GULP, partialTick);
        pose.swallow = Tasting.swallow(motion.acting(partialTick));
        pose.savour = motion.action(DragonAction.SAVOUR, partialTick);
        pose.spit = motion.action(DragonAction.SPIT, partialTick);
        pose.delight = motion.action(DragonAction.DELIGHT, partialTick);
        pose.ride = motion.action(DragonAction.RIDE, partialTick);
        pose.dance = motion.action(DragonAction.DANCE, partialTick);
        pose.dancing = motion.acting(partialTick);
        pose.shield = motion.action(DragonAction.SHIELD, partialTick);
        pose.curious = motion.emotion(Emotion.CURIOUS, partialTick);
        pose.happy = motion.emotion(Emotion.HAPPY, partialTick);
        pose.sad = motion.emotion(Emotion.SAD, partialTick);
        pose.angry = motion.emotion(Emotion.ANGRY, partialTick);
        pose.protective = motion.emotion(Emotion.PROTECTIVE, partialTick);
        pose.bored = motion.emotion(Emotion.BORED, partialTick);
        pose.annoyed = motion.emotion(Emotion.ANNOYED, partialTick);
        pose.tired = motion.emotion(Emotion.TIRED, partialTick);
        pose.excited = motion.emotion(Emotion.EXCITED, partialTick);
    }

    @Override
    protected boolean shouldShowName(GuardianDragon dragon) {
        return false;
    }

    @Override
    public ResourceLocation getTextureLocation(GuardianDragon dragon) {
        return TEXTURE;
    }
}
