package com.enderguardian.client;

import com.enderguardian.EnderGuardian;
import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.GuardianDragon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The arm that holds the food up to her mouth, seen by others and by the player. */
@Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID, value = Dist.CLIENT)
public final class FeedingArm {
    private static final double NEAR = 14.0;

    private FeedingArm() {
    }

    /** 0: the arm hangs down, 1: it is stretched out. */
    private static float weight(LivingEntity player, float partialTick) {
        float weight = 0.0F;
        for (GuardianDragon dragon : player.level().getEntitiesOfClass(GuardianDragon.class, player.getBoundingBox().inflate(NEAR))) {
            if (dragon.lookTarget() == player) {
                weight = Math.max(weight, dragon.motion.action(DragonAction.FEED, partialTick));
            }
        }
        return weight;
    }

    public static void pose(PlayerModel<?> model, LivingEntity entity, float age) {
        // The model is also used in the inventory and for other creatures, there nothing is stretched out.
        if (!(entity instanceof Player)) {
            return;
        }
        float weight = weight(entity, Minecraft.getInstance().getFrameTime());
        if (weight < 0.01F) {
            return;
        }
        boolean right = entity.getMainArm() == HumanoidArm.RIGHT;
        ModelPart arm = right ? model.rightArm : model.leftArm;
        arm.xRot = Mth.lerp(weight, arm.xRot, -1.75F + Mth.sin(age * 0.2F) * 0.04F);
        arm.yRot = Mth.lerp(weight, arm.yRot, right ? -0.10F : 0.10F);
        arm.zRot = Mth.lerp(weight, arm.zRot, 0.0F);
        (right ? model.rightSleeve : model.leftSleeve).copyFrom(arm);
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        float weight = weight(player, event.getPartialTick());
        if (weight > 0.01F) {
            float side = player.getMainArm() == HumanoidArm.RIGHT ? -1.0F : 1.0F;
            event.getPoseStack().translate(side * weight * 0.30F, weight * 0.22F, weight * -0.55F);
        }
    }
}
