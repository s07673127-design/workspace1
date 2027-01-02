package com.mcatogether.client;

import com.mcatogether.Config;
import com.mcatogether.McaTogether;
import com.mojang.blaze3d.vertex.PoseStack;
import forge.net.conczin.mca.MCAClient;
import forge.net.conczin.mca.client.model.PlayerEntityExtendedModel;
import forge.net.conczin.mca.entity.VillagerEntityMCA;
import forge.net.conczin.mca.entity.ai.relationship.Gender;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/** Pajamas in bed and swimwear in the bath. Only the picture is another one: what they really wear stays as it is. */
public final class Wear {
    private static final ResourceLocation[] PAJAMAS = pictures("pajamas_", 4);
    private static final ResourceLocation[] WOMAN = pictures("swim_woman_", 3);
    private static final ResourceLocation[] MAN = pictures("swim_man_", 3);

    private Wear() {
    }

    private static ResourceLocation[] pictures(String name, int count) {
        ResourceLocation[] all = new ResourceLocation[count];
        for (int i = 0; i < count; i++) {
            all[i] = McaTogether.id("textures/entity/wear/" + name + i + ".png");
        }
        return all;
    }

    /** Instead of their clothes, or null. Everybody has their own. */
    @Nullable
    public static ResourceLocation of(LivingEntity who) {
        Stage.Role role = Stage.of(who);
        ResourceLocation[] all;
        if (role != null && role.act().bath()) {
            boolean woman = who instanceof VillagerEntityMCA npc ? npc.getGenetics().getGender() == Gender.FEMALE
                    : MCAClient.getGeneticsPlayerData(who.getUUID()).map(data -> data.getGenetics().getGender() == Gender.FEMALE).orElse(false);
            all = woman ? WOMAN : MAN;
        } else if (Config.PAJAMAS.get() && (role != null && role.act().inBed() || who instanceof VillagerEntityMCA && who.isSleeping())) {
            all = PAJAMAS;
        } else {
            return null;
        }
        return all[Math.floorMod(who.getUUID().hashCode(), all.length)];
    }

    /** Players have no clothes of MCA that could be changed, so theirs is drawn over the skin. */
    public static void draw(HumanoidModel<?> model, LivingEntity who, PoseStack pose, MultiBufferSource buffers, int light) {
        ResourceLocation wear = who instanceof AbstractClientPlayer && !who.isInvisible() ? of(who) : null;
        if (wear == null) {
            return;
        }
        pose.pushPose();
        pose.scale(1.07F, 1.01F, 1.16F);
        boolean head = model.head.visible;
        boolean hat = model.hat.visible;
        model.head.visible = false;
        model.hat.visible = false;
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(wear)), light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        model.head.visible = head;
        model.hat.visible = hat;
        pose.popPose();
        if (model instanceof PlayerModel<?> player) {
            // The jacket of the skin would look out; the game decides anew about these before every figure.
            for (ModelPart part : new ModelPart[]{player.jacket, player.leftSleeve, player.rightSleeve, player.leftPants, player.rightPants}) {
                part.visible = false;
            }
            if (model instanceof PlayerEntityExtendedModel<?> extended) {
                extended.breastsWear.visible = false;
            }
        }
    }
}
