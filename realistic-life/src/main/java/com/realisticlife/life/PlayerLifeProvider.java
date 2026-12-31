package com.realisticlife.life;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

final class PlayerLifeProvider implements ICapabilitySerializable<CompoundTag> {
    private final PlayerLife life;
    private final LazyOptional<PlayerLife> optional;

    PlayerLifeProvider(Player player) {
        life = new PlayerLife(player);
        optional = LazyOptional.of(() -> life);
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        return PlayerLife.CAPABILITY.orEmpty(capability, optional);
    }

    @Override
    public CompoundTag serializeNBT() {
        return life.save();
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        life.load(tag);
    }
}
