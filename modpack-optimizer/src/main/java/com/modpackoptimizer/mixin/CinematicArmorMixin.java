package com.modpackoptimizer.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.ForgeHooksClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Cinematic Interactions draws bent legs by the campfire and names their armour texture
 * "textures/models/armor/" + material. A material from a mod is called "mod:name", so the result was no
 * valid name and the game crashed. The mod's name goes to the front, as the game itself does it. Armour with a model
 * of its own may have no such texture at all; it is left out instead of being drawn in the pink of a missing one.
 */
@Mixin(targets = "dev.dyslexic.cinematic.client.CampfireArmor", remap = false)
abstract class CinematicArmorMixin {
    private static final String FOLDER = "textures/models/armor/";
    private static final String NOTHING = "modpackoptimizer:textures/nothing.png";

    @Redirect(
            method = "draw",
            at = @At(value = "INVOKE", target = "Lnet/minecraftforge/client/ForgeHooksClient;getArmorTexture(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;Ljava/lang/String;Lnet/minecraft/world/entity/EquipmentSlot;Ljava/lang/String;)Ljava/lang/String;"),
            remap = false)
    private static String modpackoptimizer$texture(Entity wearer, ItemStack stack, String usual, EquipmentSlot slot, String type) {
        int colon = usual.indexOf(':');
        if (colon > 0 && usual.startsWith(FOLDER)) {
            usual = usual.substring(FOLDER.length(), colon + 1) + FOLDER + usual.substring(colon + 1);
        }
        String texture = ForgeHooksClient.getArmorTexture(wearer, stack, usual, slot, type);
        ResourceLocation name = ResourceLocation.tryParse(texture);
        return name != null && Minecraft.getInstance().getResourceManager().getResource(name).isPresent() ? texture : NOTHING;
    }
}
