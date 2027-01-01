package com.wildcrowntweaks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.wildcrowntweaks.WildcrownTweaks;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid = WildcrownTweaks.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientSetup {
    private ClientSetup() {
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WildcrownTweaks.BABY_CREEPER.get(), BabyRenderer::new);
    }

    /** Some models of food do not name the picture of their crumbs, which were pink and black then. They take the picture of the food itself. */
    @SubscribeEvent
    public static void onModels(ModelEvent.ModifyBakingResult event) {
        for (Item item : ForgeRegistries.ITEMS) {
            ModelResourceLocation place = new ModelResourceLocation(ForgeRegistries.ITEMS.getKey(item), "inventory");
            BakedModel model = item.isEdible() ? event.getModels().get(place) : null;
            if (model == null || model.isCustomRenderer() || !isMissing(model.getParticleIcon(ModelData.EMPTY))) {
                continue;
            }
            TextureAtlasSprite crumbs = picture(model);
            if (crumbs != null) {
                event.getModels().put(place, new BakedModelWrapper<>(model) {
                    @Override
                    public TextureAtlasSprite getParticleIcon() {
                        return crumbs;
                    }

                    @Override
                    public TextureAtlasSprite getParticleIcon(ModelData data) {
                        return crumbs;
                    }
                });
            }
        }
    }

    private static TextureAtlasSprite picture(BakedModel model) {
        RandomSource random = RandomSource.create(42);
        for (int side = -1; side < 6; side++) {
            for (BakedQuad quad : model.getQuads(null, side < 0 ? null : Direction.from3DDataValue(side), random, ModelData.EMPTY, null)) {
                if (!isMissing(quad.getSprite())) {
                    return quad.getSprite();
                }
            }
        }
        return null;
    }

    private static boolean isMissing(TextureAtlasSprite sprite) {
        return sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation());
    }

    private static final class BabyRenderer extends CreeperRenderer {
        private BabyRenderer(EntityRendererProvider.Context context) {
            super(context);
            shadowRadius *= 0.5F;
        }

        @Override
        protected void scale(Creeper creeper, PoseStack pose, float partialTick) {
            super.scale(creeper, pose, partialTick);
            pose.scale(0.5F, 0.5F, 0.5F);
        }
    }
}
