package com.realisticlife.clothing;

import com.realisticlife.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraftforge.registries.RegistryObject;

/** Washing in water sources, water cauldrons and washing tubs resets both counters and nothing else. */
public final class ClothingWashing {
    private ClothingWashing() {
    }

    public static void registerCauldron() {
        for (RegistryObject<ClothingItem> item : ModItems.CLOTHING) {
            CauldronInteraction.WATER.put(item.get(), (state, level, pos, player, hand, stack) -> {
                if (!Contamination.isDirty(stack)) {
                    return InteractionResult.PASS;
                }
                wash(level, player, pos, stack);
                if (!level.isClientSide) {
                    LayeredCauldronBlock.lowerFillLevel(state, level, pos);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            });
        }
    }

    public static void wash(Level level, Player player, BlockPos pos, ItemStack stack) {
        if (level instanceof ServerLevel server) {
            Contamination.clean(stack);
            server.playSound(null, pos, SoundEvents.AMBIENT_UNDERWATER_EXIT, SoundSource.PLAYERS, 0.6F, 1.3F);
            server.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                    16, 0.25, 0.1, 0.25, 0.1);
        }
    }
}
