package com.civilizations.citizen;

import com.civilizations.api.Civilization;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

final class CitizenProvider implements ICapabilitySerializable<CompoundTag> {
    private final Citizen citizen;
    private final LazyOptional<Citizen> optional;

    CitizenProvider(Civilization civilization) {
        citizen = new Citizen(civilization);
        optional = LazyOptional.of(() -> citizen);
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        return Citizen.CAPABILITY.orEmpty(capability, optional);
    }

    @Override
    public CompoundTag serializeNBT() {
        return citizen.save();
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        citizen.load(tag);
    }
}
