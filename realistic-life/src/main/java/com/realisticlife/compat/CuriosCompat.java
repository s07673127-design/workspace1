package com.realisticlife.compat;

import com.realisticlife.clothing.ClothingItem;
import com.realisticlife.clothing.ClothingType;
import com.realisticlife.life.PlayerLife;
import com.realisticlife.registry.ModItems;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

import java.util.UUID;

/** The clothing slots in the list of Curios beside the inventory. Curios is optional; without it they are kept by this mod. */
public final class CuriosCompat {
    public static final boolean LOADED = ModList.get().isLoaded("curios");

    private CuriosCompat() {
    }

    public static String slot(ClothingType type) {
        return "realisticlife_" + type.id();
    }

    public static void register() {
        if (LOADED) {
            Access.register();
        }
    }

    /** @return the one place of Curios for this kind of clothing, or null while there is none */
    @Nullable
    public static IItemHandlerModifiable stacks(Player player, ClothingType type) {
        return LOADED ? Access.stacks(player, type) : null;
    }

    /** False while the little button beside the slot hides the piece. */
    public static boolean isShown(Player player, ClothingType type) {
        return !LOADED || Access.isShown(player, type);
    }

    /** Gives the bra slot to adult female characters only. */
    public static void updateSlots(Player player, PlayerLife life) {
        if (LOADED) {
            Access.updateSlots(player, life);
        }
    }

    /** The only class that touches Curios, loaded when it is there. */
    private static final class Access {
        private static final UUID BRA_SLOT = UUID.fromString("6f0a5a52-6d0b-4c1e-9f6e-0d5d1c1a7b34");

        private static void register() {
            ICurioItem rules = new ICurioItem() {
                @Override
                public boolean canEquip(SlotContext context, ItemStack stack) {
                    PlayerLife life = context.entity() instanceof Player player ? PlayerLife.get(player) : null;
                    return life != null && stack.getItem() instanceof ClothingItem item
                            && slot(item.type()).equals(context.identifier()) && life.canWear(stack);
                }
            };
            for (RegistryObject<ClothingItem> item : ModItems.CLOTHING) {
                CuriosApi.registerCurio(item.get(), rules);
            }
        }

        @Nullable
        private static ICurioStacksHandler handler(Player player, ClothingType type) {
            return CuriosApi.getCuriosInventory(player).resolve().flatMap(curios -> curios.getStacksHandler(slot(type))).orElse(null);
        }

        @Nullable
        private static IItemHandlerModifiable stacks(Player player, ClothingType type) {
            ICurioStacksHandler handler = handler(player, type);
            return handler == null || handler.getStacks().getSlots() == 0 ? null : handler.getStacks();
        }

        private static boolean isShown(Player player, ClothingType type) {
            ICurioStacksHandler handler = handler(player, type);
            return handler == null || handler.getRenders().isEmpty() || handler.getRenders().get(0);
        }

        private static void updateSlots(Player player, PlayerLife life) {
            ICurioStacksHandler bra = handler(player, ClothingType.BRA);
            if (bra != null && bra.getModifiers().containsKey(BRA_SLOT) != ClothingType.BRA.isAvailable(life)) {
                if (ClothingType.BRA.isAvailable(life)) {
                    bra.addPermanentModifier(new AttributeModifier(BRA_SLOT, "Realistic Life", 1.0, AttributeModifier.Operation.ADDITION));
                } else {
                    bra.removeModifier(BRA_SLOT);
                }
            }
        }
    }
}
