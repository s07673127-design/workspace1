package com.wildcrowntweaks.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.wildcrowntweaks.client.HandsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hold My Items shows flat items from the side; here they turn their face a little to the player. Names: in development and in the released game. */
@Mixin(ItemInHandRenderer.class)
abstract class HeldItemMixin {
    @Inject(method = {"renderItem", "m_269530_"}, at = @At("HEAD"), remap = false)
    private void wildcrowntweaks$before(LivingEntity holder, ItemStack stack, ItemDisplayContext context, boolean left, PoseStack pose, MultiBufferSource buffers,
                                        int light, CallbackInfo info) {
        pose.pushPose();
        if (stack.is(Items.PUFFERFISH) && holder.isUsingItem() && holder.getUseItem() == stack) {
            // Munch bites pieces out of all flat food; the pufferfish of Hold My Items is a solid model, so it gets smaller with every bite
            float eaten = Mth.clamp(holder.getTicksUsingItem() / (float) stack.getUseDuration(), 0, 1);
            float rest = 1 - 0.15F * (int) (eaten * 5);
            pose.scale(rest, rest, rest);
        }
        if (!context.firstPerson() || stack.isEmpty() || !HandsConfig.SPEC.isLoaded() || !HandsConfig.ENABLED.get()) {
            return;
        }
        if (stack.getUseAnimation() == UseAnim.BLOCK) {
            if (!holder.isUsingItem()) {
                float size = HandsConfig.SHIELD_SIZE.get().floatValue();
                pose.translate(0, -HandsConfig.SHIELD_DOWN.get(), 0);
                pose.scale(size, size, size);
            }
        } else if (!Minecraft.getInstance().getItemRenderer().getModel(stack, holder.level(), holder, 0).isGui3d()) {
            pose.mulPose(Axis.YP.rotationDegrees(HandsConfig.TURN.get().floatValue() * (left ? -1 : 1)));
            float size = HandsConfig.SIZE.get().floatValue();
            pose.scale(size, size, size);
        }
    }

    @Inject(method = {"renderItem", "m_269530_"}, at = @At("RETURN"), remap = false)
    private void wildcrowntweaks$after(LivingEntity holder, ItemStack stack, ItemDisplayContext context, boolean left, PoseStack pose, MultiBufferSource buffers,
                                       int light, CallbackInfo info) {
        pose.popPose();
    }
}
