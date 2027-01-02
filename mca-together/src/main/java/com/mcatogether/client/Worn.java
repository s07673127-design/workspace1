package com.mcatogether.client;

import com.mcatogether.Act;
import com.mcatogether.McaTogether;
import com.mcatogether.Net;
import com.mcatogether.OutfitItem;
import com.mcatogether.Outfits;
import com.mcatogether.Shop;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** The outfit that somebody tries on. It is drawn over what they wear and goes on and off over the head. */
@Mod.EventBusSubscriber(modid = McaTogether.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class Worn {
    private static final Map<Integer, String> CLOTHES = new HashMap<>();
    private static final Map<String, Integer> COLORS = new HashMap<>();

    private Worn() {
    }

    public static void put(Net.Dress dress) {
        CLOTHES.put(dress.npc(), dress.clothes());
    }

    static void clear() {
        CLOTHES.clear();
    }

    private static float at(float age, float from, float to) {
        float t = Mth.clamp((age - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static void draw(HumanoidModel<?> model, LivingEntity who, PoseStack pose, MultiBufferSource buffers, int light, float partialTick) {
        Stage.Role role = Stage.of(who);
        String clothes = CLOTHES.get(who.getId());
        ResourceLocation texture = clothes == null ? null : ResourceLocation.tryParse(clothes);
        if (role == null || role.act() != Act.TRY_ON || !role.npc || texture == null || who.isInvisible()) {
            return;
        }
        float age = role.age(partialTick);
        float on = at(age, 34, 66) * (role.show.detail() == Outfits.LIKED ? 1 : 1 - at(age, 156, 190));
        if (on <= 0.02F) {
            return;
        }
        pose.pushPose();
        // Gathered above the head at first, then it comes down and gets its length.
        pose.translate(0, -0.95F * (1 - on), 0);
        pose.scale(1.07F, Mth.lerp(on, 0.3F, 1.03F), 1.12F);
        pose.translate(0, -0.012F, 0);
        boolean head = model.head.visible;
        boolean hat = model.hat.visible;
        model.head.visible = false;
        model.hat.visible = false;
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        model.head.visible = head;
        model.hat.visible = hat;
        pose.popPose();
    }

    // ---- the folded outfit has the colour of the cloth ---------------------------------------------------------------

    @SubscribeEvent
    public static void onColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> layer == 0 ? COLORS.computeIfAbsent(OutfitItem.clothes(stack), Worn::color) : -1, Shop.OUTFIT.get());
    }

    /** The middle colour of the front of the body. */
    private static int color(String clothes) {
        ResourceLocation texture = ResourceLocation.tryParse(clothes);
        var file = texture == null || clothes.isEmpty() ? null : Minecraft.getInstance().getResourceManager().getResource(texture).orElse(null);
        if (file == null) {
            return 0xB08A5A;
        }
        try (var in = file.open(); NativeImage image = NativeImage.read(in)) {
            int scale = Math.max(1, image.getWidth() / 64);
            long red = 0;
            long green = 0;
            long blue = 0;
            int count = 0;
            for (int x = 20 * scale; x < 28 * scale; x++) {
                for (int y = 20 * scale; y < 32 * scale; y++) {
                    int pixel = image.getPixelRGBA(x, y);
                    if (pixel >>> 24 > 128) {
                        red += pixel & 255;
                        green += pixel >> 8 & 255;
                        blue += pixel >> 16 & 255;
                        count++;
                    }
                }
            }
            if (count == 0) {
                return 0xB08A5A;
            }
            // A little lighter: the picture of the item has its own shadows.
            return light(red / count) << 16 | light(green / count) << 8 | light(blue / count);
        } catch (IOException e) {
            return 0xB08A5A;
        }
    }

    private static int light(long value) {
        return (int) Math.min(255, value * 1.25 + 18);
    }
}
