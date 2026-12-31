package com.simpfey.kih.network;
public class KihModVariables {
    public static class WorldVariables extends net.minecraft.world.level.saveddata.SavedData {
        public boolean reviveS;
        public static WorldVariables get(net.minecraft.world.level.LevelAccessor world) { return null; }
        public void syncData(net.minecraft.world.level.LevelAccessor world) {}
        @Override public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag) { return tag; }
    }
}
