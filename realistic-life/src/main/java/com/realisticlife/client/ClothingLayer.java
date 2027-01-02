package com.realisticlife.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.realisticlife.RealisticLife;
import com.realisticlife.clothing.ClothingItem;
import com.realisticlife.clothing.ClothingType;
import com.realisticlife.clothing.Contamination;
import com.realisticlife.config.ClientConfig;
import com.realisticlife.life.PlayerLife;
import forge.net.conczin.mca.MCAClient;
import forge.net.conczin.mca.client.model.PlayerEntityExtendedModel;
import forge.net.conczin.mca.client.model.VillagerEntityModelMCA;
import forge.net.conczin.mca.entity.VillagerLike;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Draws the plain undergarment that every character starts with, then underpants, bra, trousers and shirt, each a
 * little wider than the one below and all of them inside normal armour. For characters of Minecraft Comes Alive the
 * shape comes from MCA's own model, so clothing follows the chosen body size, and the medieval shirt and trousers look
 * like the outfit chosen in MCA.
 */
public final class ClothingLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation UNDERGARMENT = RealisticLife.id("textures/clothing/undergarment.png");
    private static final ResourceLocation UNDERGARMENT_FEMALE =
            RealisticLife.id("textures/clothing/undergarment_female.png");
    /** The upper or lower half alone, below the fitted underwear of adult female characters that replaces the other. */
    private static final ResourceLocation UNDERGARMENT_TOP = RealisticLife.id("textures/clothing/undergarment_female_top.png");
    private static final ResourceLocation UNDERGARMENT_BOTTOM =
            RealisticLife.id("textures/clothing/undergarment_female_bottom.png");
    /** Worn textures by name, one for each stage of dirt. */
    private static final Map<String, ResourceLocation[]> TEXTURES = new HashMap<>();

    private final Shape undergarment;
    /** Null if MCA's outfit layer was not found. */
    @Nullable
    private final McaOutfitLayer outfits;
    /** Whether the player being drawn has the villager body. */
    private boolean villager;
    /** MCA's data of an adult female player who keeps her own flat skin, null for everybody else. */
    @Nullable
    private VillagerLike<?> figure;
    private AbstractClientPlayer wearer;
    private final Map<ClothingType, Shape> shapes = new EnumMap<>(ClothingType.class);

    /**
     * The same garment for normal player models, for MCA's body with the player's own skin and for MCA's villager body,
     * whose arms are always wide.
     */
    private record Shape(PlayerModel<AbstractClientPlayer> vanilla, PlayerEntityExtendedModel<AbstractClientPlayer> player,
                         PlayerEntityExtendedModel<AbstractClientPlayer> villager) {
        static Shape create(float inflation, boolean slim) {
            CubeDeformation size = new CubeDeformation(inflation);
            return new Shape(new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(size, slim), 64, 64).bakeRoot(), slim),
                    mca(size, slim), mca(size, false));
        }

        private static PlayerEntityExtendedModel<AbstractClientPlayer> mca(CubeDeformation size, boolean slim) {
            return new PlayerEntityExtendedModel<>(LayerDefinition.create(
                    VillagerEntityModelMCA.bodyData(size, slim), 64, 64).bakeRoot(), slim);
        }
    }

    public ClothingLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, boolean slim,
                         @Nullable McaOutfitLayer outfits) {
        super(parent);
        this.outfits = outfits;
        undergarment = Shape.create(0.27F, slim);
        shapes.put(ClothingType.UNDERWEAR, Shape.create(0.30F, slim));
        shapes.put(ClothingType.BRA, Shape.create(0.30F, slim));
        shapes.put(ClothingType.TROUSERS, Shape.create(0.35F, slim));
        shapes.put(ClothingType.SHIRT, Shape.create(0.41F, slim));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        PlayerLife life = PlayerLife.get(player);
        if (life == null || player.isInvisible() || player.isSpectator()) {
            return;
        }
        villager = MCAClient.useVillagerRenderer(player.getUUID());
        wearer = player;
        figure = hasFemaleCut(life) && isFree(player, EquipmentSlot.CHEST) && !MCAClient.useGeneticsRenderer(player.getUUID())
                ? MCAClient.getPlayerData(player.getUUID()).orElse(null) : null;
        int overlay = LivingEntityRenderer.getOverlayCoords(player, 0.0F);
        ResourceLocation linen = undergarment(life);
        if (linen != null) {
            draw(undergarment, linen, pose, buffers, light, overlay, false, false);
        }
        draw(player, life, ClothingType.UNDERWEAR, pose, buffers, light, overlay);
        if (life.isFemale()) {
            draw(player, life, ClothingType.BRA, pose, buffers, light, overlay);
        }
        ResourceLocation outfit = outfits == null || !ClientConfig.OUTFIT_WITH_CLOTHES.get() ? null : outfits.texture(player);
        if (outfit == null) {
            draw(player, life, ClothingType.SHIRT, pose, buffers, light, overlay);
            draw(player, life, ClothingType.TROUSERS, pose, buffers, light, overlay);
        } else {
            drawOutfit(player, life, outfit, pose, buffers, light, overlay);
        }
    }

    private static ResourceLocation texture(String name, int stage) {
        return TEXTURES.computeIfAbsent(name, key -> {
            ResourceLocation[] stages = new ResourceLocation[Contamination.RUINED + 1];
            for (int i = Contamination.CLEAN; i <= Contamination.RUINED; i++) {
                stages[i] = RealisticLife.id("textures/clothing/" + key + "_" + i + ".png");
            }
            return stages;
        })[stage];
    }

    /** The linen stays wherever nothing else covers the body; null if the bra and the underwear cover it all. */
    private static ResourceLocation undergarment(PlayerLife life) {
        if (!hasFemaleCut(life)) {
            return UNDERGARMENT;
        }
        boolean top = isWorn(life, ClothingType.BRA, "bra");
        boolean bottom = isWorn(life, ClothingType.UNDERWEAR, "underwear");
        return top ? bottom ? null : UNDERGARMENT_BOTTOM : bottom ? UNDERGARMENT_TOP : UNDERGARMENT_FEMALE;
    }

    private static boolean isWorn(PlayerLife life, ClothingType type, String texture) {
        return life.visibleClothing(type).getItem() instanceof ClothingItem item
                && item.texture().equals(texture);
    }

    /** Adult female characters wear the fitted cut. */
    private static boolean hasFemaleCut(PlayerLife life) {
        return life.isFemale() && life.isAdult();
    }

    /** The raised parts would stick out of armour. */
    private static boolean isFree(AbstractClientPlayer player, EquipmentSlot slot) {
        return !(player.getItemBySlot(slot).getItem() instanceof ArmorItem);
    }

    private void draw(AbstractClientPlayer player, PlayerLife life, ClothingType type, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ItemStack stack = life.visibleClothing(type);
        if (stack.getItem() instanceof ClothingItem item) {
            String name = item.texture();
            if (hasFemaleCut(life) && (name.equals("shirt") || name.equals("underwear"))) {
                name += "_female";
            }
            draw(shapes.get(type), texture(name, Contamination.stage(stack)), pose, buffers, light, overlay,
                    type == ClothingType.SHIRT && isFree(player, EquipmentSlot.CHEST),
                    type == ClothingType.TROUSERS && isFree(player, EquipmentSlot.LEGS) && isFree(player, EquipmentSlot.FEET));
        }
    }

    /** The shirt brings the upper part of MCA's outfit and its hat, the trousers bring the legs. */
    private void drawOutfit(AbstractClientPlayer player, PlayerLife life, ResourceLocation outfit, PoseStack pose,
                            MultiBufferSource buffers, int light, int overlay) {
        ItemStack shirt = life.visibleClothing(ClothingType.SHIRT);
        ItemStack trousers = life.visibleClothing(ClothingType.TROUSERS);
        if (shirt.getItem() instanceof ClothingItem) {
            ResourceLocation texture = DirtyOutfits.get(outfit, Contamination.stage(shirt));
            draw(shapes.get(ClothingType.SHIRT), texture, pose, buffers, light, overlay, isFree(player, EquipmentSlot.CHEST),
                    false, Part.UPPER);
            if (isFree(player, EquipmentSlot.HEAD)) {
                outfits.renderHead(pose, buffers, light, texture);
            }
        }
        if (trousers.getItem() instanceof ClothingItem) {
            draw(shapes.get(ClothingType.TROUSERS), DirtyOutfits.get(outfit, Contamination.stage(trousers)), pose, buffers,
                    light, overlay, false, isFree(player, EquipmentSlot.LEGS) && isFree(player, EquipmentSlot.FEET), Part.LEGS);
        }
    }

    private enum Part {
        ALL, UPPER, LEGS
    }

    private void draw(Shape shape, ResourceLocation texture, PoseStack pose, MultiBufferSource buffers, int light,
                      int overlay, boolean raisedTop, boolean raisedLegs) {
        draw(shape, texture, pose, buffers, light, overlay, raisedTop, raisedLegs, Part.ALL);
    }

    private void draw(Shape shape, ResourceLocation texture, PoseStack pose, MultiBufferSource buffers, int light,
                      int overlay, boolean raisedTop, boolean raisedLegs, Part part) {
        PlayerModel<AbstractClientPlayer> parent = getParentModel();
        PlayerModel<AbstractClientPlayer> model;
        if (parent instanceof PlayerEntityExtendedModel<AbstractClientPlayer> extended) {
            PlayerEntityExtendedModel<AbstractClientPlayer> mca = villager ? shape.villager() : shape.player();
            mca.copyVisibility(parent);
            extended.copyPropertiesTo(mca);
            model = mca;
        } else if (figure != null) {
            // MCA gives no figure to normal skins; the clothing still follows the one set in its editor.
            PlayerEntityExtendedModel<AbstractClientPlayer> mca = shape.player();
            mca.copyVisibility(parent);
            parent.copyPropertiesTo(mca);
            mca.jacket.copyFrom(parent.body);
            mca.leftSleeve.copyFrom(parent.leftArm);
            mca.rightSleeve.copyFrom(parent.rightArm);
            mca.leftPants.copyFrom(parent.leftLeg);
            mca.rightPants.copyFrom(parent.rightLeg);
            mca.applyVillagerDimensions(figure, wearer.isCrouching());
            ToiletAnimation.alignChest(mca, wearer);
            model = mca;
        } else {
            parent.copyPropertiesTo(shape.vanilla());
            shape.vanilla().body.visible = parent.body.visible;
            shape.vanilla().leftArm.visible = parent.leftArm.visible;
            shape.vanilla().rightArm.visible = parent.rightArm.visible;
            shape.vanilla().leftLeg.visible = parent.leftLeg.visible;
            shape.vanilla().rightLeg.visible = parent.rightLeg.visible;
            model = shape.vanilla();
        }
        if (part == Part.LEGS) {
            model.body.visible = model.leftArm.visible = model.rightArm.visible = false;
        } else if (part == Part.UPPER) {
            model.leftLeg.visible = model.rightLeg.visible = false;
        }
        // The outer parts of the model are the vest, the cuffs and the boots.
        model.head.visible = model.hat.visible = false;
        model.jacket.visible = raisedTop && model.body.visible;
        model.leftSleeve.visible = raisedTop && model.leftArm.visible;
        model.rightSleeve.visible = raisedTop && model.rightArm.visible;
        model.leftPants.visible = raisedLegs && model.leftLeg.visible;
        model.rightPants.visible = raisedLegs && model.rightLeg.visible;
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        model.renderToBuffer(pose, buffer, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
    }
}
