package com.wildcrownpeoples.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.wildcrownpeoples.People;
import com.wildcrownpeoples.entity.Member;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BowItem;
import net.minecraftforge.fml.ModList;

/**
 * Shows the peoples with the looks of Hundred Years War, taken from that mod while the game runs. Nothing of it is copied:
 * without the mod they wear skins of the game itself.
 */
final class MemberRenderer extends HumanoidMobRenderer<Member, HumanoidModel<Member>> {
    private static final String ID = "hundred_years_war";
    private static final String[] RAIDERS = {"boss/desert_raider_boss1m", "desert_raider1m", "desert_raider2m", "desert_raider3m", "desert_raider4m",
            "desert_raider5f", "desert_raider6f", "assassin/desert_raider_assassin1m", "assassin/desert_raider_assassin2m", "commander/desert_raider_commander1m"};
    private static final String[] ELVES = {"mage/mage1m", "wood_elf_archer/wood_elf_archer1", "wood_elf_archer/wood_elf_archer2", "wood_elf_archer/wood_elf_archer3",
            "wood_elf_warrior/wood_elf_warrior1", "wood_elf_warrior/wood_elf_warrior2", "mage/mage2f", "wood_elf_warrior/wood_elf_warrior1"};
    /** Model and picture belong together. */
    private static final String[][] SAMURAI = {{"mounted_samurai_age_4_2", "mounted_samurai_age_42m"}, {"samurai_age_4_2", "samurai_age_42m"},
            {"samurai_age_2_2", "samurai_age_22m"}, {"samurai_age_1_2", "samurai_age_12m"}, {"onna_musha_age_3_1", "onna_musha_age_31f"},
            {"onna_musha_age_4_2", "onna_musha_age_42f"}, {"yumi_ashigaru_age_3_1", "yumi_ashigaru_age_31m"}, {"yumi_ashigaru_age_4_1", "yumi_ashigaru_age_41m"}};

    private final HumanoidModel<Member>[] models;
    private final ResourceLocation[] pictures;

    @SuppressWarnings("unchecked")
    MemberRenderer(EntityRendererProvider.Context context, People people) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
        models = new HumanoidModel[people.looks];
        pictures = new ResourceLocation[people.looks];
        boolean there = ModList.get().isLoaded(ID);
        for (int i = 0; i < people.looks; i++) {
            models[i] = model;
            if (there) {
                String folder = switch (people) {
                    case RAIDER -> "desert_raider/desert_raider_default/" + RAIDERS[i];
                    case ELF -> "wood_elf/wood_elf_default/" + ELVES[i];
                    case SAMURAI -> "japanese/japanese_" + SAMURAI[i][1];
                };
                pictures[i] = new ResourceLocation(ID, "textures/entity/" + folder + ".png");
                if (people == People.SAMURAI) {
                    try {
                        models[i] = new HumanoidModel<>(context.bakeLayer(new ModelLayerLocation(new ResourceLocation(ID, "eastasia/japanese_" + SAMURAI[i][0]), "main")));
                    } catch (RuntimeException e) {
                        // Another version of that mod with other models.
                        pictures[i] = null;
                    }
                }
            }
            if (pictures[i] == null || Minecraft.getInstance().getResourceManager().getResource(pictures[i]).isEmpty()) {
                models[i] = model;
                pictures[i] = DefaultPlayerSkin.getDefaultSkin(new java.util.UUID(people.ordinal(), i * 7L));
            }
        }
    }

    private int look(Member member) {
        return Math.min(member.look(), models.length - 1);
    }

    @Override
    public void render(Member member, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        model = models[look(member)];
        HumanoidModel.ArmPose held = member.getMainHandItem().isEmpty() ? HumanoidModel.ArmPose.EMPTY
                : member.getMainHandItem().getItem() instanceof BowItem && member.isAggressive() ? HumanoidModel.ArmPose.BOW_AND_ARROW : HumanoidModel.ArmPose.ITEM;
        boolean right = member.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
        HumanoidModel.ArmPose other = member.getItemInHand(InteractionHand.OFF_HAND).isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
        model.rightArmPose = right ? held : other;
        model.leftArmPose = right ? other : held;
        super.render(member, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(Member member) {
        return pictures[look(member)];
    }
}
