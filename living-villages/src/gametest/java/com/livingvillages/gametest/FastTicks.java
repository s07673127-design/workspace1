package com.livingvillages.gametest;

import com.livingvillages.LivingVillages;
import net.minecraft.Util;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.GameTestTicker;
import net.minecraft.gametest.framework.TestCommand;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

/** Runs the tests on an installed Forge server, where Forge switches game tests off, and without waiting between ticks (-Dlv.fast=true). */
@Mod.EventBusSubscriber(modid = LivingVillages.ID)
public final class FastTicks {
    private static final boolean FAST = Boolean.getBoolean("lv.fast");

    private FastTicks() {
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        if (FAST && FMLLoader.isProduction()) {
            GameTestRegistry.register(VillageGameTests.class);
            TestCommand.register(event.getDispatcher());
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (FAST && event.phase == TickEvent.Phase.END) {
            if (FMLLoader.isProduction()) {
                GameTestTicker.SINGLETON.tick();
            }
            if (event.getServer().getTickCount() < 40) {
                return;
            }
            ObfuscationReflectionHelper.setPrivateValue(MinecraftServer.class, event.getServer(), Util.getMillis() - 50L, "f_129726_");
        }
    }
}
