package com.livingcape;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

import java.util.Locale;

@Mod(LivingCape.ID)
public final class LivingCape {
    public static final String ID = "livingcape";

    public enum Mode {
        OWN, DARK, OFF;

        Component text() {
            return Component.translatable("button.livingcape." + name().toLowerCase(Locale.ROOT));
        }
    }

    public static final ForgeConfigSpec.EnumValue<Mode> MODE;
    public static final ForgeConfigSpec.DoubleValue WIND;
    private static final ForgeConfigSpec SPEC;

    static {
        var builder = new ForgeConfigSpec.Builder();
        MODE = builder.comment("OWN: capes of the accounts. DARK: the player at this computer wears a dark torn cloak. OFF: no capes.").defineEnum("cape", Mode.OWN);
        WIND = builder.comment("How strongly the wind moves capes, 0 turns it off.").defineInRange("wind", 1.0, 0.0, 5.0);
        SPEC = builder.build();
    }

    public LivingCape() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, SPEC);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            MinecraftForge.EVENT_BUS.addListener(LivingCape::onScreen);
            MinecraftForge.EVENT_BUS.register(CapeRenderer.class);
        });
    }

    /** The button in the main menu and in the pause menu. */
    private static void onScreen(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof TitleScreen) && !(event.getScreen() instanceof PauseScreen)) {
            return;
        }
        int width = 2 * 6 + Math.max(90, Minecraft.getInstance().font.width(Component.translatable("button.livingcape.dark")));
        event.addListener(Button.builder(MODE.get().text(), button -> {
            MODE.set(Mode.values()[(MODE.get().ordinal() + 1) % Mode.values().length]);
            MODE.save();
            button.setMessage(MODE.get().text());
        }).bounds(event.getScreen().width - width - 6, 6, width, 20).tooltip(Tooltip.create(Component.translatable("button.livingcape.tip"))).build());
    }
}
